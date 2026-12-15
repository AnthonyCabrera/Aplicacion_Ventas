package com.aplicacionventas.app.data

import Dinero
import Producto
import androidx.room.withTransaction
import com.aplicacionventas.app.data.local.*
import java.time.Instant
import javax.inject.Inject

data class RenglonCarrito(val producto: Producto, val cantidad: Int) {
    init { require(cantidad > 0) { "La cantidad debe ser un entero positivo." } }
    val subtotal get() = Dinero.multiplicarCentavos(producto.precioVentaCentavos, cantidad)
    val costo get() = Dinero.multiplicarCentavos(producto.costoCompraCentavos, cantidad)
}
data class TotalesVenta(val total: Long, val ganancia: Long)
fun calcularTotales(renglones: List<RenglonCarrito>): TotalesVenta {
    val total = renglones.fold(0L) { suma, r -> Dinero.sumarCentavos(suma, r.subtotal) }
    val costo = renglones.fold(0L) { suma, r -> Dinero.sumarCentavos(suma, r.costo) }
    return TotalesVenta(total, Dinero.restarCentavos(total, costo))
}
data class SolicitudVenta(
    val clave: String, val nombre: String, val clienteId: Long,
    val renglones: List<RenglonCarrito>, val pagoCentavos: Long
)
data class VentaGuardada(val id: Long, val total: Long, val pagado: Long, val pendiente: Long)
interface VentasRepositorio { suspend fun guardar(solicitud: SolicitudVenta): VentaGuardada }

class VentasRepositorioRoom @Inject constructor(private val base: VentasDatabase) : VentasRepositorio {
    override suspend fun guardar(solicitud: SolicitudVenta): VentaGuardada = base.withTransaction {
        val dao = base.ventasDao()
        require(solicitud.clave.isNotBlank())
        // La misma confirmación puede reintentarse sin crear otra venta ni otro pago.
        dao.porSolicitud(solicitud.clave)?.let { existente ->
            val total = existente.detalles.fold(0L) { s, d ->
                Dinero.sumarCentavos(s, Dinero.multiplicarCentavos(d.precioCentavos, d.cantidad))
            }
            val pagado = existente.pagos.fold(0L) { s, p -> Dinero.sumarCentavos(s, p.importeCentavos) }
            return@withTransaction VentaGuardada(existente.venta.id, total, pagado, Dinero.restarCentavos(total, pagado))
        }
        require(solicitud.nombre.isNotBlank()) { "Escribe un nombre para la venta." }
        require(solicitud.renglones.isNotEmpty()) { "Agrega al menos un producto." }
        require(solicitud.renglones.map { it.producto.id }.distinct().size == solicitud.renglones.size) { "Hay productos repetidos." }
        val cliente = requireNotNull(base.catalogoDao().buscarCliente(solicitud.clienteId)) { "Selecciona un cliente existente." }
        solicitud.renglones.forEach { r ->
            val actual = requireNotNull(base.catalogoDao().buscarProducto(r.producto.id)) { "Un producto ya no existe." }
            require(actual.activo) { "${actual.nombre} está archivado. Quítalo del carrito." }
            require(actual.nombre == r.producto.nombre && actual.costoCompraCentavos == r.producto.costoCompraCentavos &&
                actual.precioVentaCentavos == r.producto.precioVentaCentavos) {
                "${actual.nombre} cambió en el catálogo. Quítalo y agrégalo de nuevo para revisar el precio."
            }
        }
        val totales = calcularTotales(solicitud.renglones)
        require(solicitud.pagoCentavos in 0L..totales.total) { "El pago no puede superar el total ni ser negativo." }
        val fecha = Instant.now().toEpochMilli()
        val id = dao.insertarVenta(VentaEntidad(solicitud = solicitud.clave, nombre = solicitud.nombre.trim(),
            clienteId = cliente.id, clienteNombre = cliente.nombre, fechaEpochMillis = fecha))
        dao.insertarDetalles(solicitud.renglones.map { r ->
            DetalleVentaEntidad(ventaId = id, productoId = r.producto.id, nombre = r.producto.nombre,
                cantidad = r.cantidad, costoCentavos = r.producto.costoCompraCentavos, precioCentavos = r.producto.precioVentaCentavos)
        })
        if (solicitud.pagoCentavos > 0) dao.insertarPago(PagoEntidad(ventaId = id,
            importeCentavos = solicitud.pagoCentavos, fechaEpochMillis = fecha))
        VentaGuardada(id, totales.total, solicitud.pagoCentavos, Dinero.restarCentavos(totales.total, solicitud.pagoCentavos))
    }
}
