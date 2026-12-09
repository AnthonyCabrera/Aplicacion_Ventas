import java.time.LocalDateTime

data class Pago(
    val id: Long,
    val fecha: LocalDateTime,
    val montoCentavos: Long
) {
    init {
        require(montoCentavos > 0L) { "El monto del pago debe ser mayor que cero." }
    }
}
