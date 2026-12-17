package com.aplicacionventas.app.ui.deudas

import Dinero
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aplicacionventas.app.data.*
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EstadoDeudas(
    val cuentas: List<CuentaCliente> = emptyList(),
    val cargando: Boolean = true, val error: String? = null
)
data class FormularioAbono(
    val abierto: Boolean = false, val ventaId: Long = 0,
    val clave: String = UUID.randomUUID().toString(), val importe: String = "",
    val origen: OrigenAbono = OrigenAbono.EFECTIVO,
    val excedente: Boolean = false, val guardando: Boolean = false,
    val intentoEnviado: Boolean = false, val descartar: Boolean = false,
    val error: String? = null, val resultado: ResultadoAbono? = null
) {
    val editable: Boolean get() = !guardando && !intentoEnviado && resultado == null
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DeudasViewModel @Inject constructor(
    private val repositorio: DeudasRepositorio, private val guardado: SavedStateHandle
) : ViewModel() {
    private val revision = MutableStateFlow(0)
    val estado = revision.flatMapLatest {
        repositorio.observar().map { EstadoDeudas(cuentas = it, cargando = false) }
            .onStart { emit(EstadoDeudas()) }
            .catch { emit(EstadoDeudas(cargando = false, error = "No se pudieron leer las cuentas. Reintenta.")) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoDeudas())

    private val mutableFormulario = MutableStateFlow(FormularioAbono(
        abierto = guardado["abierto"] ?: false, ventaId = guardado["ventaId"] ?: 0L,
        clave = guardado["clave"] ?: UUID.randomUUID().toString(),
        importe = guardado["importe"] ?: "",
        origen = OrigenAbono.valueOf(guardado["origen"] ?: OrigenAbono.EFECTIVO.name),
        excedente = guardado["excedente"] ?: false,
        intentoEnviado = guardado["intentoEnviado"] ?: false
    ))
    val formulario = mutableFormulario.asStateFlow()

    private fun actualizar(s: FormularioAbono) {
        guardado["abierto"] = s.abierto; guardado["ventaId"] = s.ventaId
        guardado["clave"] = s.clave; guardado["importe"] = s.importe
        guardado["origen"] = s.origen.name; guardado["excedente"] = s.excedente
        guardado["intentoEnviado"] = s.intentoEnviado
        mutableFormulario.value = s
    }
    fun abrir(ventaId: Long) {
        val s = formulario.value
        if (s.guardando) return
        if (s.intentoEnviado && s.resultado == null) {
            actualizar(s.copy(abierto = true, error = "Reintenta la confirmación pendiente de esta venta antes de iniciar otro abono."))
        } else actualizar(FormularioAbono(abierto = true, ventaId = ventaId))
    }
    fun editar(importe: String = formulario.value.importe,
        origen: OrigenAbono = formulario.value.origen,
        excedente: Boolean = formulario.value.excedente) {
        val s = formulario.value
        if (!s.editable) return
        actualizar(s.copy(importe = importe, origen = origen,
            excedente = excedente && origen == OrigenAbono.EFECTIVO,
            clave = UUID.randomUUID().toString(), error = null))
    }
    fun cerrar() {
        val s = formulario.value
        if (s.guardando) return
        when {
            s.resultado != null -> actualizar(FormularioAbono())
            s.intentoEnviado -> actualizar(s.copy(abierto = false))
            s.importe.isNotBlank() -> actualizar(s.copy(descartar = true))
            else -> actualizar(FormularioAbono())
        }
    }
    fun seguirEditando() { actualizar(formulario.value.copy(descartar = false)) }
    fun descartar() { if (formulario.value.editable) actualizar(FormularioAbono()) }
    fun reintentarLectura() { revision.value++ }

    fun guardar() {
        val s = formulario.value
        if (!s.abierto || s.guardando || s.resultado != null) return
        val importe = try {
            Dinero.textoACentavos(s.importe).also { require(it > 0) { "El importe debe ser mayor que cero." } }
        } catch (error: IllegalArgumentException) {
            actualizar(s.copy(error = error.message)); return
        }
        actualizar(s.copy(guardando = true, intentoEnviado = true, error = null))
        viewModelScope.launch {
            try {
                val resultado = repositorio.registrar(SolicitudAbono(s.clave, s.ventaId, importe, s.origen, s.excedente))
                actualizar(formulario.value.copy(guardando = false, resultado = resultado))
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalArgumentException) {
                actualizar(formulario.value.copy(guardando = false, intentoEnviado = false, error = error.message))
            } catch (_: Exception) {
                // Conserva exactamente la intención: si ya se guardó, el reintento devuelve el mismo resultado.
                actualizar(formulario.value.copy(guardando = false,
                    error = "No se pudo confirmar el resultado. Reintenta el mismo abono; no se duplicará."))
            }
        }
    }
}
