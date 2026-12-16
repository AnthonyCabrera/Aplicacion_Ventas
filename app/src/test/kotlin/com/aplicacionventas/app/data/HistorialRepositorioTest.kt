package com.aplicacionventas.app.data

import android.app.Application
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.aplicacionventas.app.data.local.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
class HistorialRepositorioTest {
    private lateinit var db: VentasDatabase
    private lateinit var repo: HistorialRepositorioRoom
    private var cliente = 0L
    private var producto = 0L
    @Before fun preparar() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), VentasDatabase::class.java).build()
        repo = HistorialRepositorioRoom(db)
        cliente = db.catalogoDao().insertarCliente(ClienteEntidad(nombre = "Ana"))
        producto = db.catalogoDao().insertarProducto(ProductoEntidad(
            nombre = "Original", costoCompraCentavos = 3000, precioVentaCentavos = 5000))
    }
    @After fun cerrar() { db.close() }

    private suspend fun insertar(clave: String, fecha: Long): Long = db.withTransaction {
        val id = db.ventasDao().insertarVenta(VentaEntidad(solicitud = clave, nombre = clave,
            clienteId = cliente, clienteNombre = "Ana", fechaEpochMillis = fecha))
        db.ventasDao().insertarDetalles(listOf(
            DetalleVentaEntidad(ventaId = id, productoId = producto, nombre = "Original",
                cantidad = 3, costoCentavos = 3000, precioCentavos = 5000),
            DetalleVentaEntidad(ventaId = id, productoId = producto, nombre = "Otro detalle histórico",
                cantidad = 1, costoCentavos = 1000, precioCentavos = 2000)))
        id
    }

    @Test fun ordenEstableYConsultasConservanInstantaneasTrasEditarCatalogos() = runBlocking {
        assertTrue(repo.observar().first().isEmpty())
        val primera = insertar("Primera", 100)
        val segunda = insertar("Segunda", 200)
        val tercera = insertar("Tercera", 200)
        val p = db.catalogoDao().buscarProducto(producto)!!
        db.catalogoDao().actualizarProducto(p.copy(nombre = "Renombrado", precioVentaCentavos = 1, activo = false))
        val c = db.catalogoDao().buscarCliente(cliente)!!
        db.catalogoDao().actualizarCliente(c.copy(nombre = "Nuevo nombre"))
        val ventas = repo.observar().first()
        assertEquals(listOf(tercera, segunda, primera), ventas.map { it.registro.venta.id })
        assertTrue(ventas.all { it.total == 17000L && it.ganancia == 7000L })
        assertTrue(ventas.all { it.registro.venta.clienteNombre == "Ana" })
        assertEquals("Original", ventas.last().registro.detalles.first { it.nombre == "Original" }.nombre)
    }

    @Test fun flujoDetectaPagosYSumaRelacionesSinMultiplicarImportes() = runBlocking {
        val id = insertar("Con pagos", 100)
        db.ventasDao().insertarPago(PagoEntidad(ventaId = id, importeCentavos = 10000, fechaEpochMillis = 100))
        val inicial = repo.observar().first().single()
        assertEquals(7000L, inicial.pendiente)
        // Espera una nueva emisión de Room al cambiar la tabla relacionada pagos.
        val cambio = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(10_000) { repo.observar().first { it.single().pagado == 12000L }.single() }
        }
        db.ventasDao().insertarPago(PagoEntidad(ventaId = id, importeCentavos = 2000, fechaEpochMillis = 200))
        val actualizado = cambio.await()
        assertEquals(17000L, actualizado.total)
        assertEquals(12000L, actualizado.pagado)
        assertEquals(5000L, actualizado.pendiente)
        assertEquals(listOf(100L, 200L), actualizado.registro.pagos.map { it.fechaEpochMillis }.sorted())
        assertEquals(1, db.ventasDao().todas().size)
    }
}
