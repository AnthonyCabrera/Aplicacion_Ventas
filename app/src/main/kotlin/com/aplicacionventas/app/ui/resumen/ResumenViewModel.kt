package com.aplicacionventas.app.ui.resumen

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aplicacionventas.app.data.ResumenDia
import com.aplicacionventas.app.data.ResumenRepositorio
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import javax.inject.Inject

data class EstadoResumen(
    val fecha: LocalDate, val zona: ZoneId,
    val sigueHoy: Boolean = true, val cargando: Boolean = true,
    val datos: ResumenDia? = null, val error: String? = null
)
private data class FechaZona(val hoy: LocalDate, val zona: ZoneId)
private data class Consulta(val fecha: LocalDate, val zona: ZoneId, val sigueHoy: Boolean, val revision: Int)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ResumenViewModel @Inject constructor(
    private val repositorio: ResumenRepositorio,
    private val guardado: SavedStateHandle,
    private val reloj: Clock
) : ViewModel() {
    private val seleccion = guardado.getStateFlow<String?>("fechaResumen", null)
    val textoFecha = guardado.getStateFlow("textoFechaResumen", "")
    private val mutableErrorFecha = MutableStateFlow<String?>(null)
    val errorFecha = mutableErrorFecha.asStateFlow()
    private val revision = MutableStateFlow(0)
    private val refrescoTiempo = MutableStateFlow(0)

    private fun fechaZona(): FechaZona {
        val zona = ZoneId.systemDefault()
        return FechaZona(reloj.instant().atZone(zona).toLocalDate(), zona)
    }
    private val contexto = merge(
        flow {
            while (true) { emit(Unit); delay(60_000) }
        },
        refrescoTiempo.map { Unit }
    ).map { fechaZona() }.distinctUntilChanged()

    val estado = combine(contexto, seleccion, revision) { contexto, seleccion, revision ->
        Consulta(seleccion?.let(LocalDate::parse) ?: contexto.hoy, contexto.zona, seleccion == null, revision)
    }.distinctUntilChanged().flatMapLatest { consulta ->
        val inicial = EstadoResumen(consulta.fecha, consulta.zona, consulta.sigueHoy)
        repositorio.observar(consulta.fecha, consulta.zona)
            .map { inicial.copy(cargando = false, datos = it) }
            .onStart { emit(inicial) }
            .catch { error ->
                emit(inicial.copy(cargando = false, error =
                    if (error is IllegalArgumentException)
                        "No se puede calcular el resumen: hay importes fuera de rango o datos inconsistentes."
                    else "No se pudo leer el resumen. Reintenta."))
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000),
        fechaZona().let { EstadoResumen(seleccion.value?.let(LocalDate::parse) ?: it.hoy, it.zona,
            sigueHoy = seleccion.value == null) })

    fun escribirFecha(texto: String) {
        guardado["textoFechaResumen"] = texto
        mutableErrorFecha.value = null
    }
    fun aplicarFecha() {
        val texto = textoFecha.value.trim()
        val fecha = try {
            require(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}").matches(texto))
            LocalDate.parse(texto)
        } catch (_: Exception) {
            mutableErrorFecha.value = "Escribe una fecha válida AAAA-MM-DD, por ejemplo 2026-12-17."
            return
        }
        guardado["fechaResumen"] = fecha.toString()
        mutableErrorFecha.value = null
        actualizarTiempo()
    }
    fun hoy() {
        guardado["fechaResumen"] = null
        guardado["textoFechaResumen"] = ""
        mutableErrorFecha.value = null
        actualizarTiempo()
    }
    fun actualizarTiempo() { refrescoTiempo.value++ }
    fun reintentar() { actualizarTiempo(); revision.value++ }
}
