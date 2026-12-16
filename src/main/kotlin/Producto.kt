/** Costos, precios y ganancias se expresan en centavos. */
data class Producto(
    val id: Long,
    val nombre: String,
    val costoCompraCentavos: Long,
    val precioVentaCentavos: Long,
    val activo: Boolean = true
) {
    init {
        require(costoCompraCentavos >= 0L) { "El costo de compra no puede ser negativo." }
        require(precioVentaCentavos >= 0L) { "El precio de venta no puede ser negativo." }
    }

    fun calcularGananciaUnitaria(): Long =
        Dinero.restarCentavos(precioVentaCentavos, costoCompraCentavos)
}
