package com.aplicacionventas.app.ui.venta

import Producto
import com.aplicacionventas.app.data.*
import com.aplicacionventas.app.ui.catalogo.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class VentaViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private class Falso : VentasRepositorio {
        var llamadas = 0
        var falla = false
        var ultima: SolicitudVenta? = null
        override suspend fun guardar(solicitud: SolicitudVenta): VentaGuardada {
            llamadas++; ultima = solicitud; delay(10)
            if (falla) throw java.io.IOException()
            val total = calcularTotales(solicitud.renglones).total
            return VentaGuardada(1, total, solicitud.pagoCentavos, total - solicitud.pagoCentavos)
        }
    }
    private fun llenar(vm: VentaViewModel) {
        vm.abrir()
        vm.cambiar { it.copy(nombre = "Venta", clienteId = 1) }
        vm.agregar(Producto(1, "Cuaderno", 3000, 5000))
        vm.cantidad(1, "3")
    }
    @Test fun doblePulsacionYBloqueoDeCampos() = runTest {
        val repo = Falso(); val vm = VentaViewModel(repo); llenar(vm)
        vm.cambiar { it.copy(forma = FormaPago.PARCIAL, importe = "100.00") }
        vm.guardar(); vm.guardar(); vm.quitar(1)
        assertTrue(vm.estado.value.guardando)
        advanceUntilIdle()
        assertEquals(1, repo.llamadas)
        assertEquals(5000L, vm.estado.value.resultado!!.pendiente)
        vm.guardar(); advanceUntilIdle(); assertEquals(1, repo.llamadas)
        vm.otra(); assertTrue(vm.estado.value.renglones.isEmpty())
    }
    @Test fun falloConservaClaveYCarritoParaReintentar() = runTest {
        val repo = Falso().apply { falla = true }; val vm = VentaViewModel(repo); llenar(vm)
        val clave = vm.estado.value.clave
        vm.guardar(); advanceUntilIdle()
        assertNotNull(vm.estado.value.error)
        assertFalse(vm.estado.value.guardando)
        assertEquals(3, vm.estado.value.renglones.single().cantidad)
        repo.falla = false; vm.guardar(); advanceUntilIdle()
        assertEquals(clave, repo.ultima!!.clave)
        assertNotNull(vm.estado.value.resultado)
    }
    @Test fun cantidadPendienteImpideGuardarHastaAplicarla() = runTest {
        val repo = Falso(); val vm = VentaViewModel(repo); llenar(vm)
        vm.escribirCantidad(1, "4")
        vm.guardar(); advanceUntilIdle()
        assertEquals(0, repo.llamadas)
        assertEquals("4", vm.estado.value.cantidadesPendientes[1L])
        vm.cantidad(1, "4"); vm.guardar(); advanceUntilIdle()
        assertEquals(20000L, vm.estado.value.resultado!!.total)
    }
    @Test fun totalDeVariosProductosYOverflow() {
        val a = RenglonCarrito(Producto(1, "A", 200, 500), 3)
        val b = RenglonCarrito(Producto(2, "B", 100, 250), 2)
        assertEquals(TotalesVenta(2000, 1200), calcularTotales(listOf(a, b)))
        assertThrows(IllegalArgumentException::class.java) {
            calcularTotales(listOf(RenglonCarrito(Producto(3, "X", 0, Long.MAX_VALUE), 2)))
        }
    }
    @Test fun validaPagoCantidadYDescarte() = runTest {
        val repo = Falso(); val vm = VentaViewModel(repo); llenar(vm)
        vm.cantidad(1, "0"); assertEquals(3, vm.estado.value.renglones.single().cantidad)
        vm.cambiar { it.copy(forma = FormaPago.PARCIAL, importe = "100.001") }
        vm.guardar(); advanceUntilIdle(); assertEquals(0, repo.llamadas)
        assertNotNull(vm.estado.value.error)
        vm.cerrar(); assertTrue(vm.estado.value.descartar)
        vm.cambiar { it.copy(descartar = false) }; assertEquals(1, vm.estado.value.renglones.size)
        vm.descartar(); assertFalse(vm.estado.value.abierto)
    }
}
