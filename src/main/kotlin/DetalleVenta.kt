/** Conserva los importes históricos en centavos al agregar el producto. */
data class DetalleVenta(
    val id: Long,
    val producto: Producto,
    val cantidad: Int,
    val precioUnitarioCentavos: Long = producto.precioVentaCentavos,
    val costoUnitarioCentavos: Long = producto.costoCompraCentavos
) {
    init {
        require(cantidad > 0) { "La cantidad debe ser mayor que cero." }
        require(precioUnitarioCentavos >= 0L) { "El precio unitario no puede ser negativo." }
        require(costoUnitarioCentavos >= 0L) { "El costo unitario no puede ser negativo." }
        // Se rechaza el detalle antes de incorporarlo a una venta si algún importe desborda.
        calcularSubtotal()
        calcularCosto()
    }

    fun calcularSubtotal(): Long = Dinero.multiplicarCentavos(precioUnitarioCentavos, cantidad)

    fun calcularCosto(): Long = Dinero.multiplicarCentavos(costoUnitarioCentavos, cantidad)

    fun calcularGanancia(): Long = Dinero.restarCentavos(calcularSubtotal(), calcularCosto())
}
