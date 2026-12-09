import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProductoTest {
    @Test
    fun calculaGananciaConCentavos() {
        val producto = Producto(1L, "Cuaderno", 2010L, 3525L)
        assertEquals(1515L, producto.calcularGananciaUnitaria())
    }

    @Test
    fun permiteUnaVentaConPerdida() {
        val producto = Producto(1L, "Cuaderno", 2000L, 1500L)
        assertEquals(-500L, producto.calcularGananciaUnitaria())
    }

    @Test
    fun rechazaCostoNegativo() {
        assertThrows(IllegalArgumentException::class.java) {
            Producto(1L, "Cuaderno", -100L, 1500L)
        }
    }

    @Test
    fun rechazaPrecioNegativo() {
        assertThrows(IllegalArgumentException::class.java) {
            Producto(1L, "Cuaderno", 1000L, -100L)
        }
    }
}
