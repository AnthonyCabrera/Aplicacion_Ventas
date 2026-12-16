package com.aplicacionventas.app.data

import Dinero
import com.aplicacionventas.app.data.local.VentaCompleta
import com.aplicacionventas.app.data.local.VentasDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject

data class VentaHistorial(
    val registro: VentaCompleta,
    val total: Long,
    val costo: Long,
    val pagado: Long
) {
    val ganancia: Long get() = Dinero.restarCentavos(total, costo)
    val pendiente: Long get() = Dinero.restarCentavos(total, pagado)
    val liquidada: Boolean get() = pendiente == 0L
}

// Se suman detalles y pagos por separado: un JOIN entre ambas listas duplicaría importes.
fun VentaCompleta.alHistorial(): VentaHistorial {
    require(detalles.isNotEmpty()) { "La venta no tiene productos." }
    var total = 0L
    var costo = 0L
    detalles.forEach {
        require(it.cantidad > 0 && it.precioCentavos >= 0 && it.costoCentavos >= 0)
        total = Dinero.sumarCentavos(total, Dinero.multiplicarCentavos(it.precioCentavos, it.cantidad))
        costo = Dinero.sumarCentavos(costo, Dinero.multiplicarCentavos(it.costoCentavos, it.cantidad))
    }
    val pagado = pagos.fold(0L) { acumulado, pago ->
        require(pago.importeCentavos > 0)
        Dinero.sumarCentavos(acumulado, pago.importeCentavos)
    }
    require(pagado <= total) { "Los pagos superan el total de la venta." }
    return VentaHistorial(this, total, costo, pagado)
}

interface HistorialRepositorio {
    fun observar(): Flow<List<VentaHistorial>>
}

class HistorialRepositorioRoom @Inject constructor(
    private val base: VentasDatabase
) : HistorialRepositorio {
    override fun observar(): Flow<List<VentaHistorial>> =
        base.ventasDao().observarHistorial()
            .map { ventas -> ventas.map { it.alHistorial() } }
            .flowOn(Dispatchers.Default)
}
