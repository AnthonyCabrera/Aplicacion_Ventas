/** El saldo y sus importes derivados se expresan en centavos. */
data class Cliente(
    val id: Long,
    val nombre: String,
    val telefono: String = "",
    /** Positivo: saldo a favor. Negativo: deuda. Cero: cuenta liquidada. */
    val saldoCentavos: Long = 0L
) {
    init {
        // Su magnitud también debe caber en Long al consultar deudaCentavos.
        require(saldoCentavos != Long.MIN_VALUE) { "La deuda del cliente excede el rango de Long." }
    }

    val deudaCentavos: Long
        get() = if (saldoCentavos < 0L) Dinero.restarCentavos(0L, saldoCentavos) else 0L

    val saldoAFavorCentavos: Long
        get() = saldoCentavos.coerceAtLeast(0L)
}
