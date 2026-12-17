package com.aplicacionventas.app.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.aplicacionventas.app.data.local.*
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
class DeudasRepositorioTest {
    private lateinit var db: VentasDatabase
    private lateinit var repo: DeudasRepositorioRoom
    private var cliente = 0L
    private var producto = 0L
    @Before fun preparar() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), VentasDatabase::class.java).build()
        repo = DeudasRepositorioRoom(db)
        cliente = db.catalogoDao().insertarCliente(ClienteEntidad(nombre = "Ana"))
        producto = db.catalogoDao().insertarProducto(ProductoEntidad(
            nombre = "Cuaderno", costoCompraCentavos = 3000, precioVentaCentavos = 5000))
    }
    @After fun cerrar() { db.close() }

    private suspend fun venta(total: Long = 15000, inicial: Long = 10000, clienteId: Long = cliente): Long =
        db.withTransaction {
            val id = db.ventasDao().insertarVenta(VentaEntidad(solicitud = UUID.randomUUID().toString(),
                nombre = "Escolar", clienteId = clienteId, clienteNombre = "Ana", fechaEpochMillis = 1))
            db.ventasDao().insertarDetalles(listOf(DetalleVentaEntidad(ventaId = id, productoId = producto,
                nombre = "Cuaderno", cantidad = 1, costoCentavos = 9000, precioCentavos = total)))
            if (inicial > 0) db.ventasDao().insertarPago(PagoEntidad(ventaId = id,
                importeCentavos = inicial, fechaEpochMillis = 1))
            id
        }
    private fun solicitud(id: Long, monto: Long, credito: Boolean = false, excedente: Boolean = false) =
        SolicitudAbono(UUID.randomUUID().toString(), id, monto,
            if (credito) OrigenAbono.SALDO_A_FAVOR else OrigenAbono.EFECTIVO, excedente)

    @Test fun liquidaConFechaPropiaYReintentaSinDuplicar() = runBlocking {
        val id = venta()
        val s = solicitud(id, 5000)
        val resultado = repo.registrar(s)
        assertEquals(0L, resultado.pendiente)
        assertEquals(resultado, DeudasRepositorioRoom(db).registrar(s))
        val completa = db.cuentasDao().venta(id)!!
        assertEquals(2, completa.pagos.size)
        assertTrue(completa.pagos.maxOf { it.fechaEpochMillis } > completa.venta.fechaEpochMillis)
        assertEquals(15000L, completa.alHistorial().pagado)
        assertEquals(0L, repo.observar().first().single().deuda)
        assertEquals(1, db.cuentasDao().movimientos(cliente).size)
        try { repo.registrar(s.copy(importe = 1)); fail("No debe reutilizar clave con otro importe") }
        catch (_: IllegalArgumentException) {}
    }

    @Test fun excedenteExplicitoYConsumoConservanCuentasDeHomonimosSeparadas() = runBlocking {
        val id = venta()
        val otroCliente = db.catalogoDao().insertarCliente(ClienteEntidad(nombre = "Ana"))
        val ajena = venta(3000, 0, otroCliente)
        val nueva = venta(5000, 0)
        val s = solicitud(id, 7000)
        try { repo.registrar(s); fail("Excedente requiere aceptación") } catch (_: IllegalArgumentException) {}
        assertEquals(1, db.cuentasDao().venta(id)!!.pagos.size)
        assertEquals(2000L, repo.registrar(s.copy(guardarExcedente = true)).creditoDisponible)
        try { repo.registrar(solicitud(ajena, 2000, credito = true)); fail("No puede usar crédito de otro cliente") }
        catch (_: IllegalArgumentException) {}
        val aplicado = repo.registrar(solicitud(nueva, 2000, credito = true))
        assertEquals(3000L, aplicado.pendiente)
        assertEquals(0L, aplicado.creditoDisponible)
        val pago = db.cuentasDao().venta(nueva)!!.pagos.single()
        assertEquals("SALDO_A_FAVOR", pago.origen)
        val cuentas = repo.observar().first()
        assertEquals(3000L, cuentas.first { it.cliente.id == cliente }.deuda)
        assertEquals(3000L, cuentas.first { it.cliente.id == otroCliente }.deuda)
        assertEquals(0L, cuentas.first { it.cliente.id == otroCliente }.credito)
    }

    @Test fun validaImportesReferenciasYVentasLiquidadasSinEscrituras() = runBlocking {
        val id = venta()
        val liquidada = venta(0, 0)
        listOf(solicitud(id, 0), solicitud(id, -1), solicitud(9999, 100),
            solicitud(liquidada, 1), solicitud(id, 5001), solicitud(id, 1, credito = true)).forEach { s ->
            try { repo.registrar(s); fail("Debió rechazar $s") } catch (_: IllegalArgumentException) {}
        }
        assertTrue(db.cuentasDao().movimientos(cliente).isEmpty())
        assertEquals(1, db.cuentasDao().venta(id)!!.pagos.size)
    }

    @Test fun creditoNoSeGastaDosVecesConConfirmacionesConcurrentes() = runBlocking {
        repo.registrar(solicitud(venta(100, 0), 2100, excedente = true))
        val a = venta(2000, 0); val b = venta(2000, 0)
        val resultados = listOf(a, b).map { id ->
            async(Dispatchers.Default) { runCatching { repo.registrar(solicitud(id, 2000, credito = true)) } }
        }.awaitAll()
        assertEquals(1, resultados.count { it.isSuccess })
        assertTrue(resultados.single { it.isFailure }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(0L, repo.observar().first().single().credito)
        assertEquals(2000L, repo.observar().first().single().deuda)
    }

    @Test fun mismoAbonoConcurrenteDevuelveMismoResultadoYUnSoloPago() = runBlocking {
        val id = venta()
        val s = solicitud(id, 3000)
        val resultados = List(2) { async(Dispatchers.Default) { repo.registrar(s) } }.awaitAll()
        assertEquals(resultados[0], resultados[1])
        assertEquals(2, db.cuentasDao().venta(id)!!.pagos.size)
        assertEquals(1, db.cuentasDao().movimientos(cliente).size)
    }

    @Test fun overflowDelCreditoYFalloDeMovimientoReviertenTodo() = runBlocking {
        repo.registrar(solicitud(venta(1, 0), Long.MAX_VALUE, excedente = true))
        val id = venta(1, 0)
        try { repo.registrar(solicitud(id, 3, excedente = true)); fail("Debe rechazar overflow") }
        catch (_: IllegalArgumentException) {}
        assertTrue(db.cuentasDao().venta(id)!!.pagos.isEmpty())
        withContext(Dispatchers.IO) {
            db.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER fallo_movimiento BEFORE INSERT ON movimientos_cuenta BEGIN SELECT RAISE(ABORT, 'fallo simulado'); END")
        }
        try { repo.registrar(solicitud(id, 1, credito = true)); fail("Debe fallar el movimiento") }
        catch (_: android.database.SQLException) {}
        assertTrue(db.cuentasDao().venta(id)!!.pagos.isEmpty())
        assertEquals(Long.MAX_VALUE - 1, repo.observar().first().single().credito)
        assertEquals(1, db.cuentasDao().movimientos(cliente).size)
    }

    @Test fun migraEsquemaDosConDatosYConservaAbonoCreditoYClaveAlReabrir() = runBlocking {
        val contexto = ApplicationProvider.getApplicationContext<Context>()
        val nombre = "migracion-deudas-${UUID.randomUUID()}.db"
        var disco: VentasDatabase? = null
        try {
            withContext(Dispatchers.IO) {
                val relativo = "schemas/com.aplicacionventas.app.data.local.VentasDatabase/2.json"
                val archivo = listOf(File(relativo), File("app/$relativo")).first { it.exists() }
                val esquema = JSONObject(archivo.readText()).getJSONObject("database")
                contexto.openOrCreateDatabase(nombre, 0, null).use { antigua ->
                    val entidades = esquema.getJSONArray("entities")
                    for (i in 0 until entidades.length()) {
                        val entidad = entidades.getJSONObject(i)
                        val tabla = entidad.getString("tableName")
                        antigua.execSQL(entidad.getString("createSql").replace("\${TABLE_NAME}", tabla))
                        val indices = entidad.optJSONArray("indices") ?: org.json.JSONArray()
                        for (j in 0 until indices.length()) {
                            antigua.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", tabla))
                        }
                    }
                    antigua.execSQL("INSERT INTO clientes VALUES (1, 'Ana', '')")
                    antigua.execSQL("INSERT INTO productos VALUES (1, 'Original', 3000, 5000, 1)")
                    antigua.execSQL("INSERT INTO ventas VALUES (1, 'anterior', 'Escolar', 1, 'Ana', 1)")
                    antigua.execSQL("INSERT INTO detalles_venta VALUES (1, 1, 1, 'Original', 3, 3000, 5000)")
                    antigua.execSQL("INSERT INTO pagos VALUES (1, 1, 10000, 1)")
                    antigua.version = 2
                }
            }
            disco = Room.databaseBuilder(contexto, VentasDatabase::class.java, nombre).build()
            val anterior = disco.cuentasDao().venta(1)!!
            assertEquals("EFECTIVO", anterior.pagos.single().origen)
            assertEquals(5000L, anterior.alHistorial().pendiente)
            assertEquals("Original", anterior.detalles.single().nombre)
            val s = SolicitudAbono("reapertura", 1, 7000, guardarExcedente = true)
            val resultado = DeudasRepositorioRoom(disco).registrar(s)
            disco.close()
            disco = Room.databaseBuilder(contexto, VentasDatabase::class.java, nombre).build()
            val reabierto = DeudasRepositorioRoom(disco)
            assertEquals(resultado, reabierto.registrar(s))
            assertEquals(2000L, reabierto.observar().first().single().credito)
            assertEquals(2, disco.cuentasDao().venta(1)!!.pagos.size)
            assertEquals(1, disco.cuentasDao().movimientos(1).size)
        } finally { disco?.close(); contexto.deleteDatabase(nombre) }
    }
}
