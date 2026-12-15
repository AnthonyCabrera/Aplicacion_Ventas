package com.aplicacionventas.app.ui.venta

import Dinero
import Producto
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aplicacionventas.app.data.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class FormaPago(val texto: String) { COMPLETO("Pago completo"), PARCIAL("Pago parcial"), FIADO("Fiado") }
data class EstadoVenta(
    val abierto: Boolean = false, val clave: String = UUID.randomUUID().toString(),
    val nombre: String = "", val clienteId: Long? = null,
    val renglones: List<RenglonCarrito> = emptyList(),
    val cantidadesPendientes: Map<Long, String> = emptyMap(),
    val forma: FormaPago = FormaPago.COMPLETO, val importe: String = "",
    val guardando: Boolean = false, val descartar: Boolean = false,
    val error: String? = null, val resultado: VentaGuardada? = null
) {
    val cambiado get() = nombre.isNotEmpty() || clienteId != null || renglones.isNotEmpty() || importe.isNotEmpty() || forma != FormaPago.COMPLETO
    val totales get() = calcularTotales(renglones)
}
@HiltViewModel
class VentaViewModel @Inject constructor(private val repo: VentasRepositorio) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoVenta())
    val estado = _estado.asStateFlow()
    fun abrir() { if (!_estado.value.abierto) _estado.value = EstadoVenta(abierto = true) }
    fun cambiar(transformar: (EstadoVenta) -> EstadoVenta) {
        if (!_estado.value.guardando && _estado.value.resultado == null) {
            try {
                val nuevo = transformar(_estado.value)
                nuevo.totales
                _estado.value = nuevo.copy(error = null)
            } catch (e: IllegalArgumentException) { _estado.value = _estado.value.copy(error = e.message) }
        }
    }
    fun agregar(p: Producto) = cambiar { s ->
        val actual = s.renglones.find { it.producto.id == p.id }
        require(actual == null || actual.cantidad < Int.MAX_VALUE) { "La cantidad es demasiado grande." }
        s.copy(renglones = if (actual == null) s.renglones + RenglonCarrito(p, 1)
            else s.renglones.map { if (it.producto.id == p.id) it.copy(cantidad = it.cantidad + 1) else it })
    }
    fun escribirCantidad(id: Long, texto: String) = cambiar { s ->
        s.copy(cantidadesPendientes = s.cantidadesPendientes + (id to texto))
    }
    fun cantidad(id: Long, texto: String) = cambiar { s ->
        val numero = texto.toIntOrNull()
        require(numero != null && numero > 0) { "La cantidad debe ser un entero positivo." }
        s.copy(renglones = s.renglones.map { if (it.producto.id == id) it.copy(cantidad = numero) else it }, cantidadesPendientes = s.cantidadesPendientes - id)
    }
    fun quitar(id: Long) = cambiar { s -> s.copy(renglones = s.renglones.filterNot { it.producto.id == id }, cantidadesPendientes = s.cantidadesPendientes - id) }
    fun cerrar() {
        val s = _estado.value
        if (!s.guardando) {
            if (s.cambiado && s.resultado == null) _estado.value = s.copy(descartar = true)
            else _estado.value = EstadoVenta()
        }
    }
    fun descartar() { if (!_estado.value.guardando) _estado.value = EstadoVenta() }
    fun otra() { if (!_estado.value.guardando) _estado.value = EstadoVenta(abierto = true) }
    fun guardar() {
        val s = _estado.value
        if (!s.abierto || s.guardando || s.resultado != null) return
        val solicitud = try {
            require(s.cantidadesPendientes.isEmpty()) { "Aplica las cantidades editadas antes de confirmar." }
            require(s.nombre.isNotBlank()) { "Escribe un nombre para la venta." }
            val cliente = requireNotNull(s.clienteId) { "Selecciona un cliente." }
            require(s.renglones.isNotEmpty()) { "Agrega al menos un producto." }
            val total = s.totales.total
            val pago = when (s.forma) {
                FormaPago.COMPLETO -> total
                FormaPago.FIADO -> 0L
                FormaPago.PARCIAL -> Dinero.textoACentavos(s.importe).also {
                    require(it > 0 && it < total) { "El pago parcial debe ser mayor que cero y menor al total." }
                }
            }
            SolicitudVenta(s.clave, s.nombre, cliente, s.renglones, pago)
        } catch (e: IllegalArgumentException) {
            _estado.value = s.copy(error = e.message)
            return
        }
        _estado.value = s.copy(guardando = true, error = null)
        viewModelScope.launch {
            try { _estado.value = _estado.value.copy(resultado = repo.guardar(solicitud)) }
            catch (e: CancellationException) { throw e }
            catch (e: IllegalArgumentException) { _estado.value = _estado.value.copy(error = e.message) }
            catch (_: Exception) { _estado.value = _estado.value.copy(error = "No se pudo guardar. Puedes reintentar; conservamos tu carrito.") }
            finally { _estado.value = _estado.value.copy(guardando = false) }
        }
    }
}
