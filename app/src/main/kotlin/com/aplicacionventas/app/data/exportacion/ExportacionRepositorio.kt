package com.aplicacionventas.app.data.exportacion

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.aplicacionventas.app.data.local.VentasDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

data class ArchivoExportado(
    val archivo: File, val nombre: String, val registros: Int,
    val capturada: Instant, val fechaResumen: LocalDate, val zona: ZoneId
)

class ExportacionRepositorio(
    private val base: VentasDatabase,
    @param:ApplicationContext private val contexto: Context,
    private val reloj: Clock,
    private val negocioId: String = "principal",
    private val nombreNegocio: () -> String = { "Mi negocio" }
) {
    private companion object { val identidadLock = Any() }

    suspend fun preparar(fecha: LocalDate, zona: ZoneId): ArchivoExportado = withContext(Dispatchers.IO) {
        val dao = base.exportacionDao()
        val instantanea = base.withTransaction {
            require(dao.contarRegistros() <= 20_000) {
                "Esta versión permite exportar hasta 20 000 registros entre todas las tablas."
            }
            InstantaneaExportacion(dao.productos(), dao.clientes(), dao.ventas(),
                dao.detalles(), dao.pagos(), dao.movimientos(), reloj.instant())
        }
        val preferencias = contexto.getSharedPreferences(if (negocioId == "principal") "identidad_exportacion" else "identidad_exportacion_$negocioId", Context.MODE_PRIVATE)
        val origen = synchronized(identidadLock) {
            val identidad = preferencias.getString("origen", null) ?: UUID.randomUUID().toString()
            // Confirmar persistencia incluso si un intento anterior falló después de cambiar la caché.
            check(preferencias.edit().putString("origen", identidad).commit()) {
                "No se pudo guardar la identidad de la exportación."
            }
            identidad
        }
        val id = UUID.randomUUID().toString()
        val hojas = instantanea.hojas(origen, id, fecha, zona, negocioId, nombreNegocio())
        val archivo = File.createTempFile("ventas-exportacion-", ".xlsx", contexto.cacheDir)
        try {
            val corrutina = currentCoroutineContext()
            archivo.outputStream().buffered().use { salida ->
                EscritorXlsx.escribir(SalidaLimitada(salida, 25L * 1024 * 1024), hojas) {
                    corrutina.ensureActive()
                }
            }
            ArchivoExportado(archivo, "Ventas_${negocioId.take(8)}_${fecha}_${id.take(8)}.xlsx",
                instantanea.registros, instantanea.capturada, fecha, zona)
        } catch (error: Throwable) {
            archivo.delete()
            throw error
        }
    }

    suspend fun guardar(preparado: ArchivoExportado, destino: Uri) = withContext(Dispatchers.IO) {
        require(destino.scheme == "content") { "El destino debe ser un documento de Android." }
        check(preparado.archivo.isFile) { "El archivo temporal ya no está disponible. Vuelve a prepararlo." }
        val corrutina = currentCoroutineContext()
        preparado.archivo.inputStream().buffered().use { entrada ->
            val salida = contexto.contentResolver.openOutputStream(destino, "wt")
                ?: error("No se pudo abrir el documento para escribir.")
            salida.use {
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    corrutina.ensureActive()
                    val cantidad = entrada.read(buffer)
                    if (cantidad < 0) break
                    it.write(buffer, 0, cantidad)
                }
                it.flush()
            }
        }
        // El proveedor confirmó la escritura/cierre. No garantiza sincronización en la nube.
    }

    suspend fun descartar(preparado: ArchivoExportado) = withContext(Dispatchers.IO) {
        // La limpieza de caché es best-effort: no convertir una copia guardada en un falso error.
        try { preparado.archivo.delete() } catch (_: SecurityException) { /* Android puede liberar la caché. */ }
        Unit
    }
}

/** Limita el ZIP ya comprimido; no implica un límite equivalente de memoria. */
private class SalidaLimitada(private val destino: OutputStream, private val maximo: Long) : OutputStream() {
    private var escritos = 0L
    private fun reservar(cantidad: Int) {
        require(escritos + cantidad <= maximo) { "El XLSX supera el límite de 25 MiB de esta versión." }
        escritos += cantidad
    }
    override fun write(b: Int) { reservar(1); destino.write(b) }
    override fun write(b: ByteArray, off: Int, len: Int) { reservar(len); destino.write(b, off, len) }
    override fun flush() = destino.flush()
    override fun close() = destino.close()
}
