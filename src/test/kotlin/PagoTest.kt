import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PagoTest {
    private val fecha = LocalDateTime.of(2026, 11, 17, 10, 0)

    @Test
    fun aceptaUnPagoDeUnCentavo() {
        val pago = Pago(1L, fecha, 1L)
        assertEquals(1L, pago.montoCentavos)
        assertEquals(fecha, pago.fecha)
    }

    @Test
    fun rechazaMontoCeroONegativo() {
        for (montoCentavos in listOf(0L, -100L)) {
            assertThrows(IllegalArgumentException::class.java) {
                Pago(1L, fecha, montoCentavos)
            }
        }
    }
}
