import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CentavosTest {
    private val sistema = Sistema()
    private val cliente = sistema.registrarCliente("Ana", "555")

    private fun producto(precioCentavos: Long, costoCentavos: Long = 0L): Producto =
        sistema.registrarProducto("Producto", costoCentavos, precioCentavos)

    private fun vender(producto: Producto, cantidad: Int = 1): Venta =
        sistema.crearVenta("Compra", cliente.id, mapOf(producto.id to cantidad))

    @Test
    fun tresUnidadesConAbonosConservanTotalGananciaYDeudaEnCentavos() {
        val producto = producto(Dinero.textoACentavos("50"), Dinero.textoACentavos("30"))
        val venta = vender(producto, 3)
        assertEquals(15000L, venta.calcularTotal())
        assertEquals(6000L, venta.calcularGanancia())
        venta.registrarPago(Dinero.textoACentavos("100"))
        assertEquals(5000L, sistema.calcularDeudaCliente(cliente.id))
        venta.registrarPago(Dinero.textoACentavos("50"))
        assertTrue(venta.estaPagada())
        assertEquals(0L, sistema.calcularDeudaCliente(cliente.id))
    }

    @Test
    fun ventaDeTotalCeroEstaPagadaSinCrearPagosDeCero() {
        val venta = vender(producto(0L), 3)
        assertTrue(venta.estaPagada())
        assertTrue(venta.pagos.isEmpty())
        assertEquals(0L, sistema.calcularDeudaCliente(cliente.id))
    }

    @Test
    fun gananciasPuedenSerNegativasSinAlterarPrecios() {
        val venta = vender(producto(3000L, 5000L), 3)
        assertEquals(9000L, venta.calcularTotal())
        assertEquals(-6000L, venta.calcularGanancia())
        assertEquals(9000L, venta.calcularSaldoPendiente())
    }

    @Test
    fun operacionesExactasAceptanLosLimitesRepresentables() {
        assertEquals(Long.MAX_VALUE, Dinero.sumarCentavos(Long.MAX_VALUE - 1L, 1L))
        assertEquals(-1L, Dinero.sumarCentavos(Long.MIN_VALUE, Long.MAX_VALUE))
        assertEquals(Long.MIN_VALUE, Dinero.restarCentavos(Long.MIN_VALUE + 1L, 1L))
        assertEquals(Long.MAX_VALUE, Dinero.multiplicarCentavos(Long.MAX_VALUE, 1))
        assertEquals(-Long.MAX_VALUE, producto(0L, Long.MAX_VALUE).calcularGananciaUnitaria())
    }

    @Test
    fun operacionesExactasRechazanResultadosFueraDeLong() {
        assertThrows(IllegalArgumentException::class.java) {
            Dinero.sumarCentavos(Long.MAX_VALUE, 1L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Dinero.restarCentavos(Long.MIN_VALUE, 1L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Dinero.multiplicarCentavos(Long.MAX_VALUE, 2)
        }
        assertThrows(IllegalArgumentException::class.java) {
            Dinero.multiplicarCentavos(Long.MIN_VALUE, -1)
        }
    }

    @Test
    fun detalleRechazaDesbordamientosDelSubtotalYDelCosto() {
        assertThrows(IllegalArgumentException::class.java) {
            DetalleVenta(1L, producto(Long.MAX_VALUE), 2)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DetalleVenta(1L, producto(0L, Long.MAX_VALUE), 2)
        }
    }

    @Test
    fun ventaConTotalFueraDeRangoNoSeGuardaNiConsumeCredito() {
        sistema.registrarAbonoCliente(cliente.id, 100L)
        val primero = producto(Long.MAX_VALUE)
        val segundo = producto(1L)
        assertThrows(IllegalArgumentException::class.java) {
            sistema.crearVenta("Inválida", cliente.id, mapOf(primero.id to 1, segundo.id to 1))
        }
        assertTrue(sistema.ventas.isEmpty())
        assertEquals(100L, sistema.calcularSaldoAFavorCliente(cliente.id))
    }

    @Test
    fun ventaConCostoAcumuladoFueraDeRangoNoSeGuarda() {
        val primero = producto(0L, Long.MAX_VALUE)
        val segundo = producto(0L, 1L)
        assertThrows(IllegalArgumentException::class.java) {
            sistema.crearVenta("Inválida", cliente.id, mapOf(primero.id to 1, segundo.id to 1))
        }
        assertTrue(sistema.ventas.isEmpty())
        assertEquals(0L, sistema.calcularDeudaCliente(cliente.id))
    }

    @Test
    fun agregarProductoNoDejaCambiosSiElTotalDesborda() {
        val venta = vender(producto(Long.MAX_VALUE))
        val anteriores = venta.detalles
        assertThrows(IllegalArgumentException::class.java) {
            venta.agregarProducto(producto(1L), 1)
        }
        assertEquals(anteriores, venta.detalles)
        assertEquals(Long.MAX_VALUE, venta.calcularTotal())
    }

    @Test
    fun agregarProductoNoDejaCambiosSiElCostoDesborda() {
        val venta = vender(producto(1L, Long.MAX_VALUE))
        val anteriores = venta.detalles
        assertThrows(IllegalArgumentException::class.java) {
            venta.agregarProducto(producto(0L, 1L), 1)
        }
        assertEquals(anteriores, venta.detalles)
        assertEquals(1L, venta.calcularTotal())
    }

    @Test
    fun limiteDeDeudaSeProtegeAlCrearVentasYAlModificarUnaVentaExistente() {
        val primera = vender(producto(Long.MAX_VALUE - 1L))
        val centavo = producto(1L)
        vender(centavo)
        assertEquals(Long.MAX_VALUE, sistema.calcularDeudaCliente(cliente.id))
        assertThrows(IllegalArgumentException::class.java) { vender(centavo) }
        assertThrows(IllegalArgumentException::class.java) { primera.agregarProducto(centavo, 1) }
        assertEquals(2, sistema.ventas.size)
        assertEquals(1, primera.detalles.size)
        assertEquals(Long.MAX_VALUE, sistema.calcularDeudaCliente(cliente.id))
        primera.registrarPago(1L)
        primera.agregarProducto(centavo, 1)
        assertEquals(Long.MAX_VALUE, sistema.calcularDeudaCliente(cliente.id))
    }

    @Test
    fun deudaAdicionalFueraDeRangoNoCambiaLaCuenta() {
        sistema.registrarDeudaCliente(cliente.id, 1L)
        val venta = vender(producto(Long.MAX_VALUE - 1L))
        assertThrows(IllegalArgumentException::class.java) {
            sistema.registrarDeudaCliente(cliente.id, 1L)
        }
        assertEquals(Long.MAX_VALUE, sistema.calcularDeudaCliente(cliente.id))
        assertTrue(venta.pagos.isEmpty())
    }

    @Test
    fun deudaMaximaPuedeLiquidarseSinNegarLongMinValue() {
        val cuenta = sistema.registrarDeudaCliente(cliente.id, Long.MAX_VALUE)
        assertEquals(Long.MAX_VALUE, cuenta.deudaCentavos)
        assertThrows(IllegalArgumentException::class.java) {
            sistema.registrarDeudaCliente(cliente.id, 1L)
        }
        assertEquals(Long.MAX_VALUE, sistema.calcularDeudaCliente(cliente.id))
        assertEquals(0L, sistema.registrarAbonoCliente(cliente.id, Long.MAX_VALUE).saldoCentavos)
        assertThrows(IllegalArgumentException::class.java) {
            Cliente(2L, "Luis", "123", saldoCentavos = Long.MIN_VALUE)
        }
    }

    @Test
    fun abonoFueraDeRangoNoRegistraPagosParciales() {
        sistema.registrarAbonoCliente(cliente.id, Long.MAX_VALUE)
        val venta = vender(producto(0L))
        venta.agregarProducto(producto(1L), 1)
        assertThrows(IllegalArgumentException::class.java) {
            sistema.registrarAbonoCliente(cliente.id, 2L)
        }
        assertTrue(venta.pagos.isEmpty())
        assertEquals(1L, venta.calcularSaldoPendiente())
        assertEquals(Long.MAX_VALUE - 1L, sistema.calcularSaldoAFavorCliente(cliente.id))
    }

    @Test
    fun pagosAcumuladosHastaLongMaxValueSonExactos() {
        val venta = vender(producto(Long.MAX_VALUE))
        venta.registrarPago(Long.MAX_VALUE - 1L)
        venta.registrarPago(1L)
        assertTrue(venta.estaPagada())
        assertEquals(0L, sistema.calcularDeudaCliente(cliente.id))
        assertEquals(2, venta.pagos.size)
    }

    @Test
    fun creditoCompensaDeudasSinDesbordarUnaSumaIntermedia() {
        sistema.registrarAbonoCliente(cliente.id, Long.MAX_VALUE)
        val primera = vender(producto(0L))
        val segunda = vender(producto(0L))
        primera.agregarProducto(producto(Long.MAX_VALUE), 1)
        segunda.agregarProducto(producto(1L), 1)
        assertEquals(1L, sistema.calcularDeudaCliente(cliente.id))
        assertEquals(0L, sistema.calcularSaldoAFavorCliente(cliente.id))
        sistema.registrarAbonoCliente(cliente.id, 1L)
        assertEquals(0L, sistema.calcularDeudaCliente(cliente.id))
    }
}
