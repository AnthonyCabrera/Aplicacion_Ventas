import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SaldoClienteTest {
    private val sistema = Sistema()
    private val ana = sistema.registrarCliente("Ana", "555")
    private val producto = sistema.registrarProducto("Cuaderno", 2000L, 3500L)

    private fun venta(cantidad: Int = 1) =
        sistema.crearVenta("Compra", ana.id, mapOf(producto.id to cantidad))

    private fun importe(esperado: Long, actual: Long) {
        assertEquals(esperado, actual)
    }

    @Test
    fun calculaDeudaDeVariasVentasYActualizaConPagosDirectos() {
        val primera = venta(2)
        venta()
        importe(10500L, sistema.calcularDeudaCliente(ana.id))
        primera.registrarPago(2000L)
        importe(8500L, sistema.calcularDeudaCliente(ana.id))
        importe(-8500L, sistema.buscarCliente(ana.id)!!.saldoCentavos)
        importe(0L, sistema.calcularSaldoAFavorCliente(ana.id))
    }

    @Test
    fun abonoLiquidaVentasEnOrdenYGuardaExcedente() {
        val primera = venta()
        val segunda = venta(2)
        sistema.registrarAbonoCliente(ana.id, 5000L)
        assertTrue(primera.estaPagada())
        importe(5500L, segunda.calcularSaldoPendiente())
        val actualizado = sistema.registrarAbonoCliente(ana.id, 6000L)
        importe(0L, actualizado.deudaCentavos)
        importe(500L, actualizado.saldoAFavorCentavos)
        assertTrue(segunda.estaPagada())
    }

    @Test
    fun anticipoSeAplicaEnComprasPosterioresSinDuplicarse() {
        sistema.registrarAbonoCliente(ana.id, 5000L)
        val primera = venta()
        assertTrue(primera.estaPagada())
        importe(3500L, primera.pagos.single().montoCentavos)
        importe(1500L, sistema.calcularSaldoAFavorCliente(ana.id))
        val segunda = venta()
        importe(2000L, segunda.calcularSaldoPendiente())
        importe(2000L, sistema.calcularDeudaCliente(ana.id))
        importe(0L, sistema.calcularSaldoAFavorCliente(ana.id))
    }

    @Test
    fun deudaAdicionalConsumeCreditoYSeLiquidaAntesDeLasVentas() {
        sistema.registrarAbonoCliente(ana.id, 1000L)
        sistema.registrarDeudaCliente(ana.id, 3000L)
        val compra = venta()
        importe(5500L, sistema.calcularDeudaCliente(ana.id))
        sistema.registrarAbonoCliente(ana.id, 2500L)
        importe(3000L, compra.calcularSaldoPendiente())
        importe(3000L, sistema.calcularDeudaCliente(ana.id))
    }

    @Test
    fun consultasYEdicionesConservanLaCuentaSinReescribirVentas() {
        val compra = venta()
        sistema.registrarAbonoCliente(ana.id, 500L)
        val actualizado = sistema.modificarCliente(ana.id, "Ana Maria", "999")
        importe(-3000L, actualizado.saldoCentavos)
        importe(-3000L, sistema.clientes.single().saldoCentavos)
        importe(-3000L, sistema.buscarClientes("MARIA").single().saldoCentavos)
        importe(3000L, sistema.calcularDeudaCliente(ana.id))
        assertEquals("Ana", compra.cliente.nombre)
        importe(0L, ana.saldoCentavos) // Los objetos entregados son instantáneas.
    }

    @Test
    fun rechazaMovimientosInvalidosSinCambiarLaCuenta() {
        val compra = venta()
        for (montoCentavos in listOf(0L, -100L)) {
            assertThrows(IllegalArgumentException::class.java) {
                sistema.registrarAbonoCliente(ana.id, montoCentavos)
            }
            assertThrows(IllegalArgumentException::class.java) {
                sistema.registrarDeudaCliente(ana.id, montoCentavos)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            sistema.registrarAbonoCliente(999L, 100L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            sistema.registrarDeudaCliente(999L, 100L)
        }
        importe(3500L, sistema.calcularDeudaCliente(ana.id))
        assertTrue(compra.pagos.isEmpty())
    }

    @Test
    fun ventaInvalidaNoConsumeElAnticipo() {
        sistema.registrarAbonoCliente(ana.id, 1000L)
        assertThrows(IllegalArgumentException::class.java) { venta(0) }
        importe(1000L, sistema.calcularSaldoAFavorCliente(ana.id))
        assertTrue(sistema.ventas.isEmpty())
    }

    @Test
    fun impideEliminarClienteConSaldoSinVentas() {
        sistema.registrarAbonoCliente(ana.id, 100L)
        assertThrows(IllegalArgumentException::class.java) { sistema.eliminarCliente(ana.id) }
        sistema.registrarDeudaCliente(ana.id, 200L)
        assertThrows(IllegalArgumentException::class.java) { sistema.eliminarCliente(ana.id) }
        sistema.registrarAbonoCliente(ana.id, 100L)
        assertTrue(sistema.eliminarCliente(ana.id))
    }

    @Test
    fun movimientosDeUnClienteNoAfectanAOtro() {
        val luis = sistema.registrarCliente("Luis", "123")
        val compra = venta()
        sistema.registrarAbonoCliente(luis.id, 10000L)
        importe(3500L, compra.calcularSaldoPendiente())
        importe(3500L, sistema.calcularDeudaCliente(ana.id))
        importe(10000L, sistema.calcularSaldoAFavorCliente(luis.id))
    }

    @Test
    fun conservaCentavosEnPagosYExcedentes() {
        sistema.registrarDeudaCliente(ana.id, 3L)
        sistema.registrarAbonoCliente(ana.id, 2L)
        importe(1L, sistema.calcularDeudaCliente(ana.id))
        sistema.registrarAbonoCliente(ana.id, 2L)
        importe(1L, sistema.calcularSaldoAFavorCliente(ana.id))
    }
}
