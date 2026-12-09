import java.math.BigDecimal

/**
 * Conversión exacta entre pesos y centavos: 12.50 pesos son 1250 centavos.
 * La entrada usa punto decimal, sin símbolo de moneda ni separadores de miles.
 * No utiliza Float ni Double y nunca redondea.
 */
object Dinero {
    private val formatoDecimal = Regex("""[0-9]+(?:\.[0-9]+)?""")

    /**
     * Lee un importe no negativo, con hasta dos decimales.
     * Acepta espacios exteriores y cero; cada operación de negocio valida si exige un monto positivo.
     * Incluso los decimales adicionales que son ceros se rechazan (por ejemplo, "12.500").
     *
     * @throws IllegalArgumentException si el texto es inválido o los centavos no caben en Long.
     */
    fun textoACentavos(texto: String): Long {
        val limpio = texto.trim()
        require(limpio.isNotEmpty()) { "El importe no puede estar vacío." }
        require(!limpio.startsWith("-")) { "El importe no puede ser negativo." }
        require(formatoDecimal.matches(limpio)) {
            "Usa solo números y un punto decimal (ejemplo: 12.50), sin separadores de miles."
        }

        val importe = BigDecimal(limpio)
        require(importe.scale() <= 2) { "El importe admite como máximo dos decimales." }

        return try {
            importe.movePointRight(2).longValueExact()
        } catch (error: ArithmeticException) {
            throw IllegalArgumentException("El importe en centavos está fuera del rango de Long.", error)
        }
    }

    /**
     * Devuelve pesos con dos decimales, sin símbolo ni separadores de miles.
     * También admite centavos negativos para representar deudas, saldos o pérdidas.
     */
    fun centavosATexto(centavos: Long): String =
        BigDecimal.valueOf(centavos, 2).toPlainString()

    /** Operaciones monetarias exactas: fallan antes de devolver un resultado fuera de rango. */
    fun sumarCentavos(primero: Long, segundo: Long): Long =
        operacionExacta { Math.addExact(primero, segundo) }

    fun restarCentavos(primero: Long, segundo: Long): Long =
        operacionExacta { Math.subtractExact(primero, segundo) }

    fun multiplicarCentavos(centavos: Long, cantidad: Int): Long =
        operacionExacta { Math.multiplyExact(centavos, cantidad.toLong()) }

    private inline fun operacionExacta(operacion: () -> Long): Long =
        try {
            operacion()
        } catch (error: ArithmeticException) {
            throw IllegalArgumentException("El resultado monetario en centavos está fuera del rango de Long.", error)
        }
}
