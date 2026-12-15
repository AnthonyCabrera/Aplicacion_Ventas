package com.aplicacionventas.app.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aplicacionventas.app.data.local.VentasDatabase
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
class RepositorioCatalogoRoomTest {
    private lateinit var base: VentasDatabase
    private lateinit var repo: RepositorioCatalogoRoom

    @Before fun preparar() {
        base = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), VentasDatabase::class.java).build()
        repo = RepositorioCatalogoRoom(base)
    }
    @After fun cerrar() { base.close() }

    @Test fun guardarYEditarConservaIdCentavosYArchivo() = runBlocking {
        val id = repo.guardarProducto(0L, " Lápiz ", 10L, 30L)
        repo.cambiarActivo(id, false)
        assertEquals(id, repo.guardarProducto(id, "Lápiz azul", 11L, 29L))
        val p = repo.observarProductos().first().single()
        assertEquals(id, p.id)
        assertEquals("Lápiz azul", p.nombre)
        assertEquals(11L, p.costoCompraCentavos)
        assertEquals(29L, p.precioVentaCentavos)
        assertFalse(p.activo)
        repo.cambiarActivo(id, true)
        assertTrue(repo.observarProductos().first().single().activo)
    }

    @Test fun clientesHomonymosTienenIdentidadesDistintasYTelefonoOpcional() = runBlocking {
        val a = repo.guardarCliente(0L, " Ana ", "")
        val b = repo.guardarCliente(0L, "Ana", " 555 ")
        assertNotEquals(a, b)
        repo.guardarCliente(a, "Ana María", " ")
        val clientes = repo.observarClientes().first().associateBy { it.id }
        assertEquals(2, clientes.size)
        assertEquals("", clientes.getValue(a).telefono)
        assertEquals("555", clientes.getValue(b).telefono)
        assertEquals("Ana María", clientes.getValue(a).nombre)
    }

    @Test fun falloDeValidacionNoDejaCambiosParciales() = runBlocking {
        val id = repo.guardarProducto(0L, "Agenda", 100L, 200L)
        rechaza { repo.guardarProducto(id, "Otro", -1L, 999L) }
        rechaza { repo.guardarProducto(0L, " ", 1L, 2L) }
        rechaza { repo.guardarCliente(0L, " ", "") }
        rechaza { repo.guardarProducto(999L, "Otro", 1L, 2L) }
        rechaza { repo.guardarCliente(999L, "Ana", "") }
        rechaza { repo.cambiarActivo(999L, false) }
        val p = repo.observarProductos().first().single()
        assertEquals("Agenda", p.nombre)
        assertEquals(100L, p.costoCompraCentavos)
        assertTrue(repo.observarClientes().first().isEmpty())
    }

    @Test fun datosConfirmadosSiguenTrasCerrarYReabrirBaseEnDisco() = runBlocking {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        val nombre = "catalogo-test-${UUID.randomUUID()}.db"
        var disco: VentasDatabase? = null
        try {
            disco = Room.databaseBuilder(contexto, VentasDatabase::class.java, nombre).build()
            val primera = RepositorioCatalogoRoom(disco)
            val idProducto = primera.guardarProducto(0L, "Agenda", 12345L, Long.MAX_VALUE)
            primera.cambiarActivo(idProducto, false)
            val idCliente = primera.guardarCliente(0L, "Ana", "")
            disco.close()
            disco = Room.databaseBuilder(contexto, VentasDatabase::class.java, nombre).build()
            val segunda = RepositorioCatalogoRoom(disco)
            val p = segunda.observarProductos().first().single()
            assertEquals(idProducto, p.id)
            assertEquals(Long.MAX_VALUE, p.precioVentaCentavos)
            assertEquals(12345L, p.costoCompraCentavos)
            assertFalse(p.activo)
            assertEquals(idCliente, segunda.observarClientes().first().single().id)
        } finally {
            disco?.close()
            // Solo se elimina la base aislada de esta prueba.
            contexto.deleteDatabase(nombre)
        }
    }

    private suspend fun rechaza(accion: suspend () -> Unit) {
        try { accion(); fail("La operación inválida debía rechazarse") }
        catch (_: IllegalArgumentException) { }
    }
}
