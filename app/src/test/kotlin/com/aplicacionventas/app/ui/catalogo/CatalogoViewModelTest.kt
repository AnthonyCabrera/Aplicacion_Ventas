package com.aplicacionventas.app.ui.catalogo

import Cliente
import Producto
import com.aplicacionventas.app.data.CatalogoRepositorio
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogoViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private class RepositorioFalso : CatalogoRepositorio {
        val productos = MutableStateFlow<List<Producto>>(emptyList())
        val clientes = MutableStateFlow<List<Cliente>>(emptyList())
        var fallarLectura = false
        var fallarEscritura = false
        var escrituras = 0
        var ultimoProducto: Producto? = null
        var ultimoCliente: Cliente? = null
        override fun observarProductos(): Flow<List<Producto>> =
            if (fallarLectura) flow { throw IOException() } else productos
        override fun observarClientes(): Flow<List<Cliente>> = clientes
        override suspend fun guardarProducto(id: Long, nombre: String, costoCentavos: Long, precioCentavos: Long): Long {
            escrituras++
            delay(10)
            if (fallarEscritura) throw IOException()
            val p = Producto(if (id == 0L) 1L else id, nombre.trim(), costoCentavos, precioCentavos)
            ultimoProducto = p
            productos.value = listOf(p)
            return p.id
        }
        override suspend fun guardarCliente(id: Long, nombre: String, telefono: String): Long {
            escrituras++
            if (fallarEscritura) throw IOException()
            val c = Cliente(if (id == 0L) 1L else id, nombre.trim(), telefono.trim())
            ultimoCliente = c
            clientes.value = listOf(c)
            return c.id
        }
        override suspend fun cambiarActivo(id: Long, activo: Boolean) {
            escrituras++
            productos.value = productos.value.map { if (it.id == id) it.copy(activo = activo) else it }
        }
    }

    @Test fun validaCamposSinEscribirNiCerrarFormulario() = runTest {
        val repo = RepositorioFalso()
        val vm = CatalogoViewModel(repo)
        vm.abrirProducto()
        vm.cambiarNombre("  ")
        vm.cambiarCosto("12.001")
        vm.cambiarPrecio("92233720368547758.08")
        vm.guardar()
        advanceUntilIdle()
        assertEquals(0, repo.escrituras)
        assertTrue(vm.editor.value.abierto)
        assertNotNull(vm.editor.value.errorNombre)
        assertNotNull(vm.editor.value.errorCosto)
        assertNotNull(vm.editor.value.errorPrecio)
        assertFalse(vm.operando.value)
    }

    @Test fun doblePulsacionGuardaUnaVezConCentavosExactos() = runTest {
        val repo = RepositorioFalso()
        val vm = CatalogoViewModel(repo)
        vm.abrirProducto()
        vm.cambiarNombre(" Lápiz ")
        vm.cambiarCosto("0.10")
        vm.cambiarPrecio("0.30")
        vm.guardar()
        vm.guardar()
        assertTrue(vm.operando.value)
        vm.cambiarPrecio("900")
        advanceUntilIdle()
        assertEquals(1, repo.escrituras)
        assertEquals(Producto(1L, "Lápiz", 10L, 30L), repo.ultimoProducto)
        assertFalse(vm.editor.value.abierto)
        assertFalse(vm.operando.value)
    }

    @Test fun falloConservaBorradorYPermiteReintentar() = runTest {
        val repo = RepositorioFalso().apply { fallarEscritura = true }
        val vm = CatalogoViewModel(repo)
        vm.abrirProducto()
        vm.cambiarNombre("Agenda")
        vm.cambiarCosto("30")
        vm.cambiarPrecio("20")
        assertEquals(-1000L, vm.editor.value.gananciaCentavos)
        vm.guardar()
        advanceUntilIdle()
        assertEquals("Agenda", vm.editor.value.datos.nombre)
        assertTrue(vm.editor.value.abierto)
        assertNotNull(vm.editor.value.errorGeneral)
        assertFalse(vm.editor.value.guardando)
        repo.fallarEscritura = false
        vm.guardar()
        advanceUntilIdle()
        assertFalse(vm.editor.value.abierto)
        assertEquals(2000L, repo.ultimoProducto!!.precioVentaCentavos)
    }

    @Test fun editarConservaIdYPrecargaImportesExactos() = runTest {
        val repo = RepositorioFalso()
        val vm = CatalogoViewModel(repo)
        vm.abrirProducto(Producto(42L, "Agenda", 201L, 399L))
        assertEquals("2.01", vm.editor.value.datos.costo)
        assertEquals("3.99", vm.editor.value.datos.precio)
        vm.cambiarNombre("Agenda azul")
        vm.guardar()
        advanceUntilIdle()
        assertEquals(42L, repo.ultimoProducto!!.id)
        assertEquals(399L, repo.ultimoProducto!!.precioVentaCentavos)
    }

    @Test fun telefonoEsOpcionalYNombreObligatorio() = runTest {
        val repo = RepositorioFalso()
        val vm = CatalogoViewModel(repo)
        vm.abrirCliente()
        vm.guardar()
        assertNotNull(vm.editor.value.errorNombre)
        vm.cambiarNombre("Ana")
        vm.guardar()
        advanceUntilIdle()
        assertEquals(Cliente(1L, "Ana", ""), repo.ultimoCliente)
        assertEquals(1, repo.escrituras)
    }

    @Test fun confirmaDescarteSoloCuandoHayCambios() = runTest {
        val vm = CatalogoViewModel(RepositorioFalso())
        vm.abrirCliente()
        vm.solicitarCerrar()
        assertFalse(vm.editor.value.abierto)
        vm.abrirCliente()
        vm.cambiarNombre("Ana")
        vm.solicitarCerrar()
        assertTrue(vm.editor.value.confirmarDescarte)
        vm.seguirEditando()
        assertEquals("Ana", vm.editor.value.datos.nombre)
        assertFalse(vm.editor.value.confirmarDescarte)
        vm.descartar()
        assertFalse(vm.editor.value.abierto)
    }

    @Test fun errorDeLecturaSeRecuperaSinDatosFicticios() = runTest {
        val repo = RepositorioFalso().apply { fallarLectura = true }
        val vm = CatalogoViewModel(repo)
        advanceUntilIdle()
        assertNotNull(vm.estado.value.error)
        assertTrue(vm.estado.value.productos.isEmpty())
        repo.fallarLectura = false
        repo.productos.value = listOf(Producto(10L, "Agenda", 100L, 200L))
        vm.recargar()
        advanceUntilIdle()
        assertNull(vm.estado.value.error)
        assertFalse(vm.estado.value.cargando)
        assertEquals(10L, vm.estado.value.productos.single().id)
    }

    @Test fun archivarNoBorraProductoYSePuedeReactivar() = runTest {
        val p = Producto(7L, "Agenda", 100L, 200L)
        val repo = RepositorioFalso().apply { productos.value = listOf(p) }
        val vm = CatalogoViewModel(repo)
        advanceUntilIdle()
        vm.cambiarActivo(p)
        advanceUntilIdle()
        val archivado = vm.estado.value.productos.single()
        assertFalse(archivado.activo)
        assertEquals(p.id, archivado.id)
        vm.cambiarActivo(archivado)
        advanceUntilIdle()
        assertTrue(vm.estado.value.productos.single().activo)
    }
}
