import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VentaTest {
    private val cliente = Cliente(1L, "Ana", "5551234567")
    private val fecha = LocalDateTime.of(2026, 11, 17, 10, 0)
    private val cuaderno = Producto(1L, "Cuaderno", 2000L, 3500L)
    private val lapiz = Producto(2L, "Lapiz", 200L, 500L)

    private fun nuevaVenta(): Venta = Venta(
        nombre = "Venta de Ana",
        fecha = fecha,
        cliente = cliente,
        detallesIniciales = listOf(DetalleVenta(1L, cuaderno, 2))
    )

    private fun assertImporte(esperado: Long, actual: Long) {
        assertEquals(esperado, actual)
    }

    @Test
    fun calculaTotalesAlAgregarOtroProducto() {
        val venta = nuevaVenta()
        venta.agregarProducto(lapiz, 3)
        assertImporte(8500L, venta.calcularTotal())
        assertImporte(3900L, venta.calcularGanancia())
        assertEquals(2, venta.detalles.map { it.id }.distinct().size)
    }

    @Test
    fun registraAbonoYLiquidaConUnSegundoPago() {
        val venta = nuevaVenta()
        assertFalse(venta.estaPagada())
        venta.registrarPago(2000L)
        assertImporte(5000L, venta.calcularSaldoPendiente())
        assertFalse(venta.estaPagada())
        venta.registrarPago(5000L)
        assertImporte(0L, venta.calcularSaldoPendiente())
        assertTrue(venta.estaPagada())
        assertEquals(2, venta.pagos.size)
        assertEquals(2, venta.pagos.map { it.id }.distinct().size)
    }

    @Test
    fun rechazaPagosInvalidosSinRegistrarlos() {
        val venta = nuevaVenta()
        for (montoCentavos in listOf(0L, -100L, 7001L)) {
            assertThrows(IllegalArgumentException::class.java) {
                venta.registrarPago(montoCentavos)
            }
        }
        assertTrue(venta.pagos.isEmpty())
        assertImporte(7000L, venta.calcularSaldoPendiente())
    }

    @Test
    fun quitaProductoPorNombreYRecalculaTotal() {
        val venta = nuevaVenta()
        venta.agregarProducto(lapiz, 3)
        venta.quitarProducto("Cuaderno")
        assertEquals(listOf(lapiz), venta.detalles.map { it.producto })
        assertImporte(1500L, venta.calcularTotal())
        assertImporte(900L, venta.calcularGanancia())
    }

    @Test
    fun noPermiteQuitarElUltimoProducto() {
        val venta = nuevaVenta()
        assertThrows(IllegalArgumentException::class.java) {
            venta.quitarProducto("Cuaderno")
        }
        assertImporte(7000L, venta.calcularTotal())
        assertEquals(1, venta.detalles.size)
    }

    @Test
    fun noPermiteReducirElTotalPorDebajoDeLoPagado() {
        val venta = nuevaVenta()
        venta.agregarProducto(lapiz, 1)
        venta.registrarPago(7100L)
        assertThrows(IllegalArgumentException::class.java) {
            venta.quitarProducto("Lapiz")
        }
        assertImporte(7500L, venta.calcularTotal())
        assertImporte(400L, venta.calcularSaldoPendiente())
        assertEquals(2, venta.detalles.size)
    }

    @Test
    fun rechazaVentaSinDetallesOConIdentificadoresRepetidos() {
        assertThrows(IllegalArgumentException::class.java) {
            Venta("Vacia", fecha, cliente, emptyList())
        }
        assertThrows(IllegalArgumentException::class.java) {
            Venta("Duplicados", fecha, cliente,
                listOf(DetalleVenta(1L, cuaderno, 1), DetalleVenta(1L, lapiz, 1)))
        }
    }

    @Test
    fun copiaLosDetallesInicialesYEntregaUnaInstantanea() {
        val iniciales = mutableListOf(DetalleVenta(1L, cuaderno, 2))
        val venta = Venta("Copia", fecha, cliente, iniciales)
        iniciales.clear()
        val anteriores = venta.detalles
        venta.agregarProducto(lapiz, 1)
        assertEquals(1, anteriores.size)
        assertEquals(2, venta.detalles.size)
        assertImporte(7500L, venta.calcularTotal())
    }
}
