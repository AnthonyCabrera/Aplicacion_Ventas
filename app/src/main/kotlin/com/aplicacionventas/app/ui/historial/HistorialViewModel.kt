package com.aplicacionventas.app.ui.historial

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aplicacionventas.app.data.HistorialRepositorio
import com.aplicacionventas.app.data.VentaHistorial
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import javax.inject.Inject

enum class EstadoPago(val texto: String) {
    TODOS("Todos"), LIQUIDADA("Liquidadas"), CON_DEUDA("Con deuda")
}

data class FiltrosHistorial(
    val desde: String = "", val hasta: String = "",
    val clienteId: Long? = null, val pago: EstadoPago = EstadoPago.TODOS
)

data class EstadoHistorial(
    val cargando: Boolean = true,
    val ventas: List<VentaHistorial> = emptyList(),
    val visibles: List<VentaHistorial> = emptyList(),
    val filtros: FiltrosHistorial = FiltrosHistorial(),
    val error: String? = null,
    val errorFiltro: String? = null
)

fun filtrarVentas(
    ventas: List<VentaHistorial>, filtros: FiltrosHistorial,
    zona: ZoneId = ZoneId.systemDefault()
): List<VentaHistorial> {
    fun fecha(texto: String): LocalDate? {
        if (texto.isBlank()) return null
        require(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}").matches(texto)) {
            "Usa fechas AAAA-MM-DD, por ejemplo 2026-12-15."
        }
        return try { LocalDate.parse(texto) } catch (_: java.time.DateTimeException) {
            throw IllegalArgumentException("Escribe una fecha que exista.")
        }
    }
    val desde = fecha(filtros.desde)
    val hasta = fecha(filtros.hasta)
    require(desde == null || hasta == null || !desde.isAfter(hasta)) {
        "La fecha Desde no puede ser posterior a Hasta."
    }
    // Comparar días locales incluye el día final completo, incluso cuando cambia el horario.
    return ventas.filter {
        val dia = Instant.ofEpochMilli(it.registro.venta.fechaEpochMillis).atZone(zona).toLocalDate()
        (desde == null || !dia.isBefore(desde)) && (hasta == null || !dia.isAfter(hasta)) &&
            (filtros.clienteId == null || it.registro.venta.clienteId == filtros.clienteId) &&
            when (filtros.pago) {
                EstadoPago.TODOS -> true
                EstadoPago.LIQUIDADA -> it.liquidada
                EstadoPago.CON_DEUDA -> !it.liquidada
            }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistorialViewModel @Inject constructor(
    repositorio: HistorialRepositorio, private val guardado: SavedStateHandle
) : ViewModel() {
    private val filtros = MutableStateFlow(FiltrosHistorial(
        desde = guardado["desde"] ?: "", hasta = guardado["hasta"] ?: "",
        clienteId = guardado["clienteId"],
        pago = EstadoPago.valueOf(guardado["pago"] ?: EstadoPago.TODOS.name)
    ))
    val seleccionada = guardado.getStateFlow<Long?>("ventaId", null)
    private val revision = MutableStateFlow(0)
    private val datos = revision.flatMapLatest {
        repositorio.observar().map { EstadoHistorial(cargando = false, ventas = it) }
            .onStart { emit(EstadoHistorial()) }
            .catch { emit(EstadoHistorial(cargando = false,
                error = "No se pudo leer el historial. Reintenta; tus ventas no se han modificado.")) }
    }
    val estado = combine(datos, filtros) { datos, filtro ->
        try {
            datos.copy(filtros = filtro, visibles = filtrarVentas(datos.ventas, filtro))
        } catch (error: IllegalArgumentException) {
            datos.copy(filtros = filtro, errorFiltro = error.message)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoHistorial(filtros = filtros.value))

    fun filtrar(nuevo: FiltrosHistorial) {
        guardado["desde"] = nuevo.desde
        guardado["hasta"] = nuevo.hasta
        guardado["clienteId"] = nuevo.clienteId
        guardado["pago"] = nuevo.pago.name
        filtros.value = nuevo
    }
    fun abrir(id: Long) { guardado["ventaId"] = id }
    fun cerrar() { guardado["ventaId"] = null }
    fun reintentar() { revision.value++ }
}
