import java.time.LocalDateTime

/**
 * Una venta pertenece a un cliente y contiene al menos un detalle.
 * Todos los cálculos y pagos usan centavos. Los ids de detalles y pagos son locales a esta venta.
 */
class Venta(
    val nombre: String,
    val fecha: LocalDateTime,
    val cliente: Cliente,
    detallesIniciales: List<DetalleVenta>
) {
    private val detallesInternos = detallesIniciales.toMutableList()
    private val pagosInternos = mutableListOf<Pago>()
    private var validarSaldoCliente: (Long) -> Unit = {}

    val detalles: List<DetalleVenta>
        get() = detallesInternos.toList()

    val pagos: List<Pago>
        get() = pagosInternos.toList()

    init {
        require(detallesInternos.isNotEmpty()) { "La venta debe contener al menos un detalle." }
        require(detallesInternos.map { it.id }.distinct().size == detallesInternos.size) {
            "Los identificadores de los detalles no pueden repetirse."
        }
        validarImportes(detallesInternos)
    }

    // Sistema instala esta validación para proteger también el saldo acumulado del cliente.
    internal fun validarCambiosDeSaldo(validacion: (Long) -> Unit) {
        validarSaldoCliente = validacion
    }

    fun agregarProducto(producto: Producto, cantidad: Int) {
        val idDetalle = (detallesInternos.maxOfOrNull { it.id } ?: 0L) + 1L
        val detalle = DetalleVenta(idDetalle, producto, cantidad)
        val nuevosDetalles = detallesInternos + detalle
        validarImportes(nuevosDetalles)
        val nuevoPendiente = Dinero.restarCentavos(totalDe(nuevosDetalles), calcularTotalPagado())
        validarSaldoCliente(nuevoPendiente)
        detallesInternos.add(detalle)
    }

    fun quitarProducto(nombreProducto: String) {
        val restantes = detallesInternos.filter { it.producto.nombre != nombreProducto }
        require(restantes.isNotEmpty()) { "La venta debe conservar al menos un detalle." }
        val nuevoTotal = totalDe(restantes)
        val pagado = calcularTotalPagado()
        require(nuevoTotal >= pagado) {
            "No se puede reducir el total por debajo del monto ya pagado."
        }
        validarSaldoCliente(Dinero.restarCentavos(nuevoTotal, pagado))
        detallesInternos.removeAll { it.producto.nombre == nombreProducto }
    }

    fun calcularTotal(): Long = totalDe(detallesInternos)

    /** Ganancia bruta, que puede ser negativa si se vende por debajo del costo. */
    fun calcularGanancia(): Long =
        Dinero.restarCentavos(calcularTotal(), costoDe(detallesInternos))

    fun calcularSaldoPendiente(): Long =
        Dinero.restarCentavos(calcularTotal(), calcularTotalPagado())

    fun estaPagada(): Boolean = calcularSaldoPendiente() == 0L

    fun registrarPago(montoCentavos: Long) {
        require(montoCentavos > 0L) { "El monto del pago debe ser mayor que cero." }
        val pendiente = calcularSaldoPendiente()
        require(montoCentavos <= pendiente) { "El pago no puede superar el saldo pendiente." }
        validarSaldoCliente(Dinero.restarCentavos(pendiente, montoCentavos))
        pagosInternos.add(
            Pago(
                id = (pagosInternos.maxOfOrNull { it.id } ?: 0L) + 1L,
                fecha = LocalDateTime.now(),
                montoCentavos = montoCentavos
            )
        )
    }

    private fun validarImportes(detalles: List<DetalleVenta>) {
        totalDe(detalles)
        costoDe(detalles)
    }

    private fun totalDe(detalles: List<DetalleVenta>): Long =
        detalles.fold(0L) { total, detalle -> Dinero.sumarCentavos(total, detalle.calcularSubtotal()) }

    private fun costoDe(detalles: List<DetalleVenta>): Long =
        detalles.fold(0L) { total, detalle -> Dinero.sumarCentavos(total, detalle.calcularCosto()) }

    private fun calcularTotalPagado(): Long =
        pagosInternos.fold(0L) { total, pago -> Dinero.sumarCentavos(total, pago.montoCentavos) }
}
