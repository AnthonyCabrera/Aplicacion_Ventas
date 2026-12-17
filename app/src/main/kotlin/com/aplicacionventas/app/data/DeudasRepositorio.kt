package com.aplicacionventas.app.data

import Dinero
import androidx.room.withTransaction
import com.aplicacionventas.app.data.local.*
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject

enum class OrigenAbono(val texto: String) {
    EFECTIVO("Dinero recibido"), SALDO_A_FAVOR("Usar saldo a favor")
}
data class SolicitudAbono(
    val clave: String, val ventaId: Long, val importe: Long,
    val origen: OrigenAbono = OrigenAbono.EFECTIVO, val guardarExcedente: Boolean = false
)
data class ResultadoAbono(
    val ventaId: Long, val aplicado: Long, val variacionCredito: Long,
    val pendiente: Long, val creditoDisponible: Long
)
data class CuentaCliente(
    val cliente: ClienteEntidad, val ventas: List<VentaHistorial>,
    val movimientos: List<MovimientoCuentaEntidad>, val deuda: Long, val credito: Long
)

private fun List<MovimientoCuentaEntidad>.credito(): Long =
    sortedBy { it.id }.fold(0L) { saldo, movimiento ->
        Dinero.sumarCentavos(saldo, movimiento.variacionCreditoCentavos).also {
            require(it >= 0) { "El saldo a favor es inconsistente." }
        }
    }

interface DeudasRepositorio {
    fun observar(): Flow<List<CuentaCliente>>
    suspend fun registrar(solicitud: SolicitudAbono): ResultadoAbono
}

class DeudasRepositorioRoom @Inject constructor(private val base: VentasDatabase) : DeudasRepositorio {
    override fun observar(): Flow<List<CuentaCliente>> = base.cuentasDao().observar().map { cuentas ->
        cuentas.map { cuenta ->
            val ventas = cuenta.ventas.map { it.alHistorial() }
                .sortedWith(compareByDescending<VentaHistorial> { it.registro.venta.fechaEpochMillis }
                    .thenByDescending { it.registro.venta.id })
            CuentaCliente(cuenta.cliente, ventas, cuenta.movimientos.sortedByDescending { it.id },
                ventas.fold(0L) { deuda, venta -> Dinero.sumarCentavos(deuda, venta.pendiente) },
                cuenta.movimientos.credito())
        }
    }.flowOn(Dispatchers.Default)

    override suspend fun registrar(solicitud: SolicitudAbono): ResultadoAbono = base.withTransaction {
        val dao = base.cuentasDao()
        require(solicitud.clave.isNotBlank()) { "Falta la referencia del abono." }
        dao.porSolicitud(solicitud.clave)?.let { anterior ->
            require(anterior.ventaId == solicitud.ventaId && anterior.importeCentavos == solicitud.importe &&
                anterior.origen == solicitud.origen.name && anterior.guardarExcedente == solicitud.guardarExcedente) {
                "La referencia ya corresponde a otro abono."
            }
            return@withTransaction anterior.resultado()
        }
        require(solicitud.importe > 0) { "El importe debe ser mayor que cero." }
        val venta = requireNotNull(dao.venta(solicitud.ventaId)) { "No existe la venta seleccionada." }.alHistorial()
        require(venta.pendiente > 0) { "Esta venta ya está liquidada. Revisa sus pagos." }
        val clienteId = venta.registro.venta.clienteId
        val credito = dao.movimientos(clienteId).credito()
        val aplicado: Long
        val variacion: Long
        when (solicitud.origen) {
            OrigenAbono.EFECTIVO -> {
                require(solicitud.importe <= venta.pendiente || solicitud.guardarExcedente) {
                    "El importe supera el pendiente. Corrígelo o marca guardar el excedente como saldo a favor."
                }
                aplicado = minOf(solicitud.importe, venta.pendiente)
                variacion = Dinero.restarCentavos(solicitud.importe, aplicado)
            }
            OrigenAbono.SALDO_A_FAVOR -> {
                require(!solicitud.guardarExcedente) { "No hay excedente al usar saldo a favor." }
                require(solicitud.importe <= credito) { "El cliente no tiene suficiente saldo a favor." }
                require(solicitud.importe <= venta.pendiente) { "El crédito aplicado no puede superar el pendiente." }
                aplicado = solicitud.importe
                variacion = Dinero.restarCentavos(0, aplicado)
            }
        }
        val nuevoCredito = Dinero.sumarCentavos(credito, variacion)
        val pendiente = Dinero.restarCentavos(venta.pendiente, aplicado)
        val fecha = Instant.now().toEpochMilli()
        // El pago nunca supera el saldo. El excedente se conserva en la cuenta del mismo cliente.
        base.ventasDao().insertarPago(PagoEntidad(ventaId = solicitud.ventaId,
            importeCentavos = aplicado, fechaEpochMillis = fecha, origen = solicitud.origen.name))
        val movimiento = MovimientoCuentaEntidad(solicitud = solicitud.clave, clienteId = clienteId,
            ventaId = solicitud.ventaId, origen = solicitud.origen.name, importeCentavos = solicitud.importe,
            guardarExcedente = solicitud.guardarExcedente, aplicadoCentavos = aplicado,
            variacionCreditoCentavos = variacion, creditoPosteriorCentavos = nuevoCredito,
            pendientePosteriorCentavos = pendiente, fechaEpochMillis = fecha)
        dao.insertar(movimiento)
        movimiento.resultado()
    }
}

private fun MovimientoCuentaEntidad.resultado() = ResultadoAbono(
    ventaId, aplicadoCentavos, variacionCreditoCentavos, pendientePosteriorCentavos, creditoPosteriorCentavos)
