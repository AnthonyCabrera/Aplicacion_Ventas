package com.aplicacionventas.app.data

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aplicacionventas.app.data.local.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
class VentasRepositorioTest {
    private lateinit var db: VentasDatabase
    private lateinit var repo: VentasRepositorioRoom
    @Before fun preparar() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), VentasDatabase::class.java).build()
        repo = VentasRepositorioRoom(db)
    }
    @After fun cerrar() { db.close() }
    private suspend fun solicitud(precio: Long = 5000, pago: Long = 10000): SolicitudVenta {
        val c = db.catalogoDao().insertarCliente(ClienteEntidad(nombre = "Ana"))
        val p = db.catalogoDao().insertarProducto(ProductoEntidad(nombre = "Cuaderno", costoCompraCentavos = 3000, precioVentaCentavos = precio))
        return SolicitudVenta(UUID.randomUUID().toString(), "Escolar", c,
            listOf(RenglonCarrito(db.catalogoDao().buscarProducto(p)!!.alModelo(), 3)), pago)
    }
    @Test fun tresUnidadesPagoParcialYReintentoSinDuplicar() = runBlocking {
        val s = solicitud()
        assertEquals(TotalesVenta(15000, 6000), calcularTotales(s.renglones))
        val resultado = repo.guardar(s)
        assertEquals(5000L, resultado.pendiente)
        assertEquals(resultado, repo.guardar(s))
        val venta = db.ventasDao().todas().single()
        assertEquals(1, venta.pagos.size)
        assertEquals(10000L, venta.pagos.single().importeCentavos)
        assertEquals(3, venta.detalles.single().cantidad)
        assertEquals(venta.venta.fechaEpochMillis, venta.pagos.single().fechaEpochMillis)
        val p = db.catalogoDao().buscarProducto(s.renglones.single().producto.id)!!
        db.catalogoDao().actualizarProducto(p.copy(nombre = "Nuevo", precioVentaCentavos = 9999))
        assertEquals(5000L, db.ventasDao().todas().single().detalles.single().precioCentavos)
    }
    @Test fun fiadaYTotalCeroNoCreanPagosCero() = runBlocking {
        assertEquals(15000L, repo.guardar(solicitud(pago = 0)).pendiente)
        assertEquals(0L, repo.guardar(solicitud(precio = 0, pago = 0)).pendiente)
        assertTrue(db.ventasDao().todas().all { it.pagos.isEmpty() })
    }
    @Test fun invalidaArchivadoCambioDePrecioYOverflowNoEscriben() = runBlocking {
        val s = solicitud()
        suspend fun rechaza(v: SolicitudVenta) {
            try { repo.guardar(v); fail("Debió rechazar") } catch (_: IllegalArgumentException) {}
            assertTrue(db.ventasDao().todas().isEmpty())
        }
        rechaza(s.copy(pagoCentavos = 15001))
        rechaza(s.copy(nombre = " "))
        rechaza(s.copy(clienteId = 999))
        rechaza(s.copy(renglones = emptyList()))
        val p = db.catalogoDao().buscarProducto(s.renglones.single().producto.id)!!
        db.catalogoDao().actualizarProducto(p.copy(activo = false))
        rechaza(s)
        db.catalogoDao().actualizarProducto(p.copy(precioVentaCentavos = Long.MAX_VALUE))
        rechaza(s)
        rechaza(s.copy(renglones = listOf(RenglonCarrito(p.copy(precioVentaCentavos = Long.MAX_VALUE).alModelo(), 3))))
    }
    @Test fun falloAlInsertarPagoRevierteVentaYDetalles() = runBlocking {
        val s = solicitud()
        withContext(Dispatchers.IO) {
            db.openHelper.writableDatabase.execSQL("CREATE TRIGGER impedir_pago BEFORE INSERT ON pagos BEGIN SELECT RAISE(ABORT, 'fallo simulado'); END")
        }
        try { repo.guardar(s); fail("Debió fallar") } catch (_: android.database.SQLException) {}
        assertTrue(db.ventasDao().todas().isEmpty())
        withContext(Dispatchers.IO) {
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM detalles_venta").use {
                assertTrue(it.moveToFirst()); assertEquals(0, it.getInt(0))
            }
        }
    }
    @Test fun migraVersionUnoConservaCatalogosYVentaSobreviveReapertura() = runBlocking {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        val nombre = "migracion-${UUID.randomUUID()}.db"
        var disco: VentasDatabase? = null
        try {
            withContext(Dispatchers.IO) {
                contexto.openOrCreateDatabase(nombre, 0, null).use { antigua ->
                    antigua.execSQL("CREATE TABLE productos (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, nombre TEXT NOT NULL, costoCompraCentavos INTEGER NOT NULL, precioVentaCentavos INTEGER NOT NULL, activo INTEGER NOT NULL)")
                    antigua.execSQL("CREATE TABLE clientes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, nombre TEXT NOT NULL, telefono TEXT NOT NULL)")
                    antigua.execSQL("INSERT INTO productos VALUES (7, 'Original', 3000, 5000, 1)")
                    antigua.execSQL("INSERT INTO clientes VALUES (9, 'Ana', '')")
                    antigua.version = 1
                }
            }
            disco = Room.databaseBuilder(contexto, VentasDatabase::class.java, nombre).build()
            val producto = disco.catalogoDao().buscarProducto(7)!!.alModelo()
            assertEquals("Ana", disco.catalogoDao().buscarCliente(9)!!.nombre)
            val s = SolicitudVenta("prueba", "Migrada", 9, listOf(RenglonCarrito(producto, 3)), 15000)
            val resultado = VentasRepositorioRoom(disco).guardar(s)
            disco.close()
            disco = Room.databaseBuilder(contexto, VentasDatabase::class.java, nombre).build()
            assertEquals(resultado, VentasRepositorioRoom(disco).guardar(s))
            assertEquals(1, disco.ventasDao().todas().size)
            assertEquals(0L, resultado.pendiente)
        } finally { disco?.close(); contexto.deleteDatabase(nombre) }
    }
}
