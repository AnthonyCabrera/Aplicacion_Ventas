import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DetalleVentaTest {
    private val producto = Producto(1L, "Cuaderno", 2010L, 3525L)

    @Test
    fun calculaSubtotalYGananciaParaVariasUnidades() {
        val detalle = DetalleVenta(1L, producto, 3)
        assertEquals(10575L, detalle.calcularSubtotal())
        assertEquals(4545L, detalle.calcularGanancia())
    }

    @Test
    fun usaLosImportesAcordadosEnElDetalle() {
        val detalle = DetalleVenta(1L, producto, 2, 3000L, 1800L)
        assertEquals(6000L, detalle.calcularSubtotal())
        assertEquals(2400L, detalle.calcularGanancia())
    }

    @Test
    fun rechazaCantidadCeroONegativa() {
        for (cantidad in listOf(0, -1)) {
            assertThrows(IllegalArgumentException::class.java) {
                DetalleVenta(1L, producto, cantidad)
            }
        }
    }

    @Test
    fun rechazaImportesUnitariosNegativos() {
        assertThrows(IllegalArgumentException::class.java) {
            DetalleVenta(1L, producto, 1, precioUnitarioCentavos = -100L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DetalleVenta(1L, producto, 1, costoUnitarioCentavos = -100L)
        }
    }
}
