package com.aplicacionventas.app.ui.exportacion

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aplicacionventas.app.data.exportacion.ArchivoExportado
import com.aplicacionventas.app.data.exportacion.ExportacionRepositorio
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class FaseExportacion { INACTIVA, PREPARANDO, LISTA, ELIGIENDO, GUARDANDO }

data class EstadoExportacion(
    val fase: FaseExportacion = FaseExportacion.INACTIVA,
    val nombre: String? = null,
    val detalle: String? = null,
    val mensaje: String? = null,
    val error: Boolean = false
)

@HiltViewModel
class ExportacionViewModel @Inject constructor(
    private val repositorio: ExportacionRepositorio,
    private val guardado: SavedStateHandle
) : ViewModel() {
    private var preparado: ArchivoExportado? = null
    private val mutableEstado = MutableStateFlow(
        if (guardado.get<Boolean>("exportacionPendiente") == true)
            EstadoExportacion(mensaje = "La exportación se interrumpió al cerrar el proceso. Vuelve a preparar el archivo; si ya elegiste un destino, puede estar vacío o incompleto.", error = true)
        else EstadoExportacion()
    )
    val estado = mutableEstado.asStateFlow()

    init { guardado["exportacionPendiente"] = false }

    fun preparar(fecha: LocalDate, zona: ZoneId) {
        if (mutableEstado.value.fase != FaseExportacion.INACTIVA) return
        guardado["exportacionPendiente"] = true
        mutableEstado.value = EstadoExportacion(fase = FaseExportacion.PREPARANDO)
        viewModelScope.launch {
            try {
                val archivo = repositorio.preparar(fecha, zona)
                preparado = archivo
                mutableEstado.value = EstadoExportacion(
                    fase = FaseExportacion.LISTA, nombre = archivo.nombre,
                    detalle = "${archivo.registros} registros. Captura: ${archivo.capturada.atZone(zona)}. Resumen: $fecha ($zona)."
                )
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (error: Exception) {
                guardado["exportacionPendiente"] = false
                mutableEstado.value = EstadoExportacion(
                    mensaje = if (error is IllegalArgumentException) error.message ?: "Los datos no se pueden exportar."
                    else "No se pudo preparar el archivo. Comprueba el espacio disponible y reintenta.",
                    error = true
                )
            }
        }
    }

    /** Se llama solo al pulsar Guardar como; nunca se relanza el selector al recomponer. */
    fun elegirDestino(): String? {
        if (mutableEstado.value.fase != FaseExportacion.LISTA) return null
        val archivo = preparado ?: return null
        mutableEstado.value = mutableEstado.value.copy(fase = FaseExportacion.ELIGIENDO, mensaje = null, error = false)
        return archivo.nombre
    }

    fun falloSelector() {
        if (mutableEstado.value.fase != FaseExportacion.ELIGIENDO) return
        mutableEstado.value = mutableEstado.value.copy(fase = FaseExportacion.LISTA,
            mensaje = "No se pudo abrir el selector de documentos. Puedes volver a intentarlo.", error = true)
    }

    fun recibirDestino(uri: Uri?) {
        val archivo = preparado
        if (archivo == null) {
            if (uri != null) mutableEstado.value = EstadoExportacion(
                mensaje = "Se perdió la preparación del archivo. El documento seleccionado puede estar vacío. Vuelve a preparar una copia.",
                error = true)
            return
        }
        if (mutableEstado.value.fase != FaseExportacion.ELIGIENDO) return
        if (uri == null) {
            mutableEstado.value = mutableEstado.value.copy(fase = FaseExportacion.LISTA,
                mensaje = "Guardado cancelado. La copia preparada sigue disponible.", error = false)
            return
        }
        mutableEstado.value = mutableEstado.value.copy(fase = FaseExportacion.GUARDANDO, mensaje = null, error = false)
        viewModelScope.launch {
            try {
                repositorio.guardar(archivo, uri)
                preparado = null
                guardado["exportacionPendiente"] = false
                mutableEstado.value = EstadoExportacion(
                    mensaje = "Copia guardada en el documento seleccionado. Los datos de la app se conservaron.")
                withContext(NonCancellable) { repositorio.descartar(archivo) }
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                mutableEstado.value = mutableEstado.value.copy(fase = FaseExportacion.LISTA,
                    mensaje = "No se pudo completar el guardado. El destino puede contener un archivo incompleto. Comprueba el espacio o la conexión del proveedor y guarda como una copia nueva. Si ya no está el temporal, descarta la preparación y vuelve a prepararla.",
                    error = true)
            }
        }
    }

    fun descartar() {
        if (mutableEstado.value.fase != FaseExportacion.LISTA) return
        val archivo = preparado ?: return
        preparado = null
        guardado["exportacionPendiente"] = false
        mutableEstado.value = EstadoExportacion(mensaje = "Preparación descartada.")
        viewModelScope.launch { withContext(NonCancellable) { repositorio.descartar(archivo) } }
    }

    override fun onCleared() {
        // Solo borra nuestro temporal privado, nunca un documento elegido por el usuario.
        preparado?.let { archivo ->
            CoroutineScope(Dispatchers.IO).launch { repositorio.descartar(archivo) }
        }
        super.onCleared()
    }
}
