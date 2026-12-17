package com.aplicacionventas.app.data

import Dinero
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject

data class ResumenDia(
    val numeroVentas: Int = 0,
    val vendido: Long = 0,
    val gananciaBruta: Long = 0,
    val pagosEnDinero: Long = 0,
    val excedentesRecibidos: Long = 0,
    val creditoAplicado: Long = 0,
    val pendienteActualVentasDelDia: Long = 0,
    val deudaTotalActual: Long = 0
) {
    val cobrado: Long get() = Dinero.sumarCentavos(pagosEnDinero, excedentesRecibidos)
}

/** Día local [inicio, siguiente inicio), cuya duración puede ser distinta de 24 horas. */
fun calcularResumen(cuentas: List<CuentaCliente>, fecha: LocalDate, zona: ZoneId): ResumenDia {
    val inicio = fecha.atStartOfDay(zona).toInstant().toEpochMilli()
    val fin = fecha.plusDays(1).atStartOfDay(zona).toInstant().toEpochMilli()
    fun delDia(instante: Long) = instante >= inicio && instante < fin
    var numero = 0
    var vendido = 0L
    var ganancia = 0L
    var dinero = 0L
    var excedentes = 0L
    var credito = 0L
    var pendiente = 0L
    var deuda = 0L
    cuentas.forEach { cuenta ->
        deuda = Dinero.sumarCentavos(deuda, cuenta.deuda)
        cuenta.ventas.forEach { venta ->
            if (delDia(venta.registro.venta.fechaEpochMillis)) {
                numero++
                vendido = Dinero.sumarCentavos(vendido, venta.total)
                ganancia = Dinero.sumarCentavos(ganancia, venta.ganancia)
                // Incluye todos los pagos confirmados hasta ahora, aunque sean de otro día.
                pendiente = Dinero.sumarCentavos(pendiente, venta.pendiente)
            }
            venta.registro.pagos.filter { delDia(it.fechaEpochMillis) }.forEach { pago ->
                when (pago.origen) {
                    OrigenAbono.EFECTIVO.name -> dinero = Dinero.sumarCentavos(dinero, pago.importeCentavos)
                    OrigenAbono.SALDO_A_FAVOR.name -> credito = Dinero.sumarCentavos(credito, pago.importeCentavos)
                    else -> throw IllegalArgumentException("Hay un origen de pago desconocido.")
                }
            }
        }
        cuenta.movimientos.filter { delDia(it.fechaEpochMillis) &&
            it.origen == OrigenAbono.EFECTIVO.name && it.variacionCreditoCentavos > 0 }.forEach {
            // Solo el excedente: el resto ya se contó en pagos. No sumar otra vez importeCentavos.
            excedentes = Dinero.sumarCentavos(excedentes, it.variacionCreditoCentavos)
        }
    }
    return ResumenDia(numero, vendido, ganancia, dinero, excedentes, credito, pendiente, deuda).also {
        it.cobrado // Validar también esta suma antes de publicar cualquier cifra.
    }
}

interface ResumenRepositorio {
    fun observar(fecha: LocalDate, zona: ZoneId): Flow<ResumenDia>
}

/** Reutiliza la lectura transaccional de cuentas, ventas, detalles, pagos y movimientos. */
class ResumenRepositorioCuentas @Inject constructor(
    private val deudas: DeudasRepositorio
) : ResumenRepositorio {
    override fun observar(fecha: LocalDate, zona: ZoneId): Flow<ResumenDia> =
        deudas.observar().map { calcularResumen(it, fecha, zona) }.flowOn(Dispatchers.Default)
}
