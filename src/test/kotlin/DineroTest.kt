import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DineroTest {
    @Test
    fun conviertePesosSinPerderCentavos() {
        val ejemplos = mapOf(
            "12.50" to 1250L,
            "12" to 1200L,
            "12.5" to 1250L,
            "0.01" to 1L,
            "0.10" to 10L,
            "0012.05" to 1205L
        )
        for ((texto, esperado) in ejemplos) {
            assertEquals("Entrada: '$texto'", esperado, Dinero.textoACentavos(texto))
        }
    }

    @Test
    fun aceptaCeroYEspaciosExteriores() {
        assertEquals(0L, Dinero.textoACentavos("0"))
        assertEquals(0L, Dinero.textoACentavos("0.00"))
        assertEquals(1250L, Dinero.textoACentavos(" \t12.50\n "))
    }

    @Test
    fun rechazaTextoVacioConUnMensajeClaro() {
        for (texto in listOf("", " ", "\t\n")) {
            val error = assertThrows(IllegalArgumentException::class.java) {
                Dinero.textoACentavos(texto)
            }
            assertEquals("El importe no puede estar vacío.", error.message)
        }
    }

    @Test
    fun rechazaImportesNegativos() {
        for (texto in listOf("-1", "-0.01", "-0", " -12.50 ")) {
            val error = assertThrows(IllegalArgumentException::class.java) {
                Dinero.textoACentavos(texto)
            }
            assertEquals("El importe no puede ser negativo.", error.message)
        }
    }

    @Test
    fun rechazaSeparadoresQuePodrianConfundirseConMiles() {
        for (texto in listOf("12,50", "1,000.00", "1.000,00", "1 000.00", "1_000.00")) {
            assertThrows(IllegalArgumentException::class.java) {
                Dinero.textoACentavos(texto)
            }
        }
    }

    @Test
    fun rechazaTextoYFormatosNoDecimales() {
        for (texto in listOf("abc", "\$12.50", "MXN 12.50", "1e2", "NaN", "Infinity",
            "+12.50", ".50", "12.", "12..50", "12 .50", "１２.５０")) {
            val error = assertThrows(IllegalArgumentException::class.java) {
                Dinero.textoACentavos(texto)
            }
            assertEquals(
                "Usa solo números y un punto decimal (ejemplo: 12.50), sin separadores de miles.",
                error.message
            )
        }
    }

    @Test
    fun rechazaMasDeDosDecimalesSinRedondear() {
        for (texto in listOf("0.001", "1.999", "12.500", "0.000")) {
            val error = assertThrows(IllegalArgumentException::class.java) {
                Dinero.textoACentavos(texto)
            }
            assertEquals("El importe admite como máximo dos decimales.", error.message)
        }
    }

    @Test
    fun aceptaElLimiteSuperiorDeLongEnCentavos() {
        assertEquals(Long.MAX_VALUE, Dinero.textoACentavos("92233720368547758.07"))
        assertEquals(Long.MAX_VALUE - 1L, Dinero.textoACentavos("92233720368547758.06"))
    }

    @Test
    fun rechazaDesbordamientosSinDevolverUnImporteAlterado() {
        for (texto in listOf("92233720368547758.08", "92233720368547759",
            "999999999999999999999999999999.99")) {
            val error = assertThrows(IllegalArgumentException::class.java) {
                Dinero.textoACentavos(texto)
            }
            assertEquals("El importe en centavos está fuera del rango de Long.", error.message)
        }
    }

    @Test
    fun formateaSiempreConDosDecimales() {
        assertEquals("0.00", Dinero.centavosATexto(0L))
        assertEquals("0.01", Dinero.centavosATexto(1L))
        assertEquals("0.10", Dinero.centavosATexto(10L))
        assertEquals("12.50", Dinero.centavosATexto(1250L))
    }

    @Test
    fun formateaSaldosNegativosYExtremosExactamente() {
        assertEquals("-0.01", Dinero.centavosATexto(-1L))
        assertEquals("-92233720368547758.08", Dinero.centavosATexto(Long.MIN_VALUE))
        assertEquals("92233720368547758.07", Dinero.centavosATexto(Long.MAX_VALUE))
    }

    @Test
    fun conversionDeIdaYVueltaConservaLosCentavosInclusoEnImportesGrandes() {
        for (centavos in listOf(0L, 1L, 10L, 1250L, 9007199254740993L,
            Long.MAX_VALUE - 1L, Long.MAX_VALUE)) {
            assertEquals(centavos, Dinero.textoACentavos(Dinero.centavosATexto(centavos)))
        }
    }
}
