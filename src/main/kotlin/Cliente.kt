import java.math.BigDecimal

data class Cliente(
    val id: Long,
    val nombre: String,
    val telefono: String,
    /** Positivo: saldo a favor. Negativo: deuda. Cero: cuenta liquidada. */
    val saldo: BigDecimal = BigDecimal.ZERO
) {
    val deuda: BigDecimal
        get() = saldo.negate().max(BigDecimal.ZERO)

    val saldoAFavor: BigDecimal
        get() = saldo.max(BigDecimal.ZERO)
}


