import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SaldoClienteTest {
    private val sistema = Sistema()
    private val ana = sistema.registrarCliente("Ana", "555")
    private val producto = sistema.registrarProducto("Cuaderno", BigDecimal("20"), BigDecimal("35"))

    private fun venta(cantidad: Int = 1) =
        sistema.crearVenta("Compra", ana.id, mapOf(producto.id to cantidad))

    private fun importe(esperado: String, actual: BigDecimal) {
        assertEquals(0, BigDecimal(esperado).compareTo(actual))
    }

    @Test
    fun calculaDeudaDeVariasVentasYActualizaConPagosDirectos() {
        val primera = venta(2)
        venta()
        importe("105", sistema.calcularDeudaCliente(ana.id))
        primera.registrarPago(BigDecimal("20"))
        importe("85", sistema.calcularDeudaCliente(ana.id))
        importe("-85", sistema.buscarCliente(ana.id)!!.saldo)
        importe("0", sistema.calcularSaldoAFavorCliente(ana.id))
    }

    @Test
    fun abonoLiquidaVentasEnOrdenYGuardaExcedente() {
        val primera = venta()
        val segunda = venta(2)
        sistema.registrarAbonoCliente(ana.id, BigDecimal("50"))
        assertTrue(primera.estaPagada())
        importe("55", segunda.calcularSaldoPendiente())
        val actualizado = sistema.registrarAbonoCliente(ana.id, BigDecimal("60"))
        importe("0", actualizado.deuda)
        importe("5", actualizado.saldoAFavor)
        assertTrue(segunda.estaPagada())
    }

    @Test
    fun anticipoSeAplicaEnComprasPosterioresSinDuplicarse() {
        sistema.registrarAbonoCliente(ana.id, BigDecimal("50"))
        val primera = venta()
        assertTrue(primera.estaPagada())
        importe("35", primera.pagos.single().monto)
        importe("15", sistema.calcularSaldoAFavorCliente(ana.id))
        val segunda = venta()
        importe("20", segunda.calcularSaldoPendiente())
        importe("20", sistema.calcularDeudaCliente(ana.id))
        importe("0", sistema.calcularSaldoAFavorCliente(ana.id))
    }

    @Test
    fun deudaAdicionalConsumeCreditoYSeLiquidaAntesDeLasVentas() {
        sistema.registrarAbonoCliente(ana.id, BigDecimal("10"))
        sistema.registrarDeudaCliente(ana.id, BigDecimal("30"))
        val compra = venta()
        importe("55", sistema.calcularDeudaCliente(ana.id))
        sistema.registrarAbonoCliente(ana.id, BigDecimal("25"))
        importe("30", compra.calcularSaldoPendiente())
        importe("30", sistema.calcularDeudaCliente(ana.id))
    }

    @Test
    fun consultasYEdicionesConservanLaCuentaSinReescribirVentas() {
        val compra = venta()
        sistema.registrarAbonoCliente(ana.id, BigDecimal("5"))
        val actualizado = sistema.modificarCliente(ana.id, "Ana Maria", "999")
        importe("-30", actualizado.saldo)
        importe("-30", sistema.clientes.single().saldo)
        importe("-30", sistema.buscarClientes("MARIA").single().saldo)
        importe("30", sistema.calcularDeudaCliente(ana.id))
        assertEquals("Ana", compra.cliente.nombre)
        importe("0", ana.saldo) // Los objetos entregados son instantáneas.
    }

    @Test
    fun rechazaMovimientosInvalidosSinCambiarLaCuenta() {
        val compra = venta()
        for (monto in listOf(BigDecimal.ZERO, BigDecimal("-1"))) {
            assertThrows(IllegalArgumentException::class.java) {
                sistema.registrarAbonoCliente(ana.id, monto)
            }
            assertThrows(IllegalArgumentException::class.java) {
                sistema.registrarDeudaCliente(ana.id, monto)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            sistema.registrarAbonoCliente(999L, BigDecimal.ONE)
        }
        assertThrows(IllegalArgumentException::class.java) {
            sistema.registrarDeudaCliente(999L, BigDecimal.ONE)
        }
        importe("35", sistema.calcularDeudaCliente(ana.id))
        assertTrue(compra.pagos.isEmpty())
    }

    @Test
    fun ventaInvalidaNoConsumeElAnticipo() {
        sistema.registrarAbonoCliente(ana.id, BigDecimal("10"))
        assertThrows(IllegalArgumentException::class.java) { venta(0) }
        importe("10", sistema.calcularSaldoAFavorCliente(ana.id))
        assertTrue(sistema.ventas.isEmpty())
    }

    @Test
    fun impideEliminarClienteConSaldoSinVentas() {
        sistema.registrarAbonoCliente(ana.id, BigDecimal.ONE)
        assertThrows(IllegalArgumentException::class.java) { sistema.eliminarCliente(ana.id) }
        sistema.registrarDeudaCliente(ana.id, BigDecimal("2"))
        assertThrows(IllegalArgumentException::class.java) { sistema.eliminarCliente(ana.id) }
        sistema.registrarAbonoCliente(ana.id, BigDecimal.ONE)
        assertTrue(sistema.eliminarCliente(ana.id))
    }

    @Test
    fun movimientosDeUnClienteNoAfectanAOtro() {
        val luis = sistema.registrarCliente("Luis", "123")
        val compra = venta()
        sistema.registrarAbonoCliente(luis.id, BigDecimal("100"))
        importe("35", compra.calcularSaldoPendiente())
        importe("35", sistema.calcularDeudaCliente(ana.id))
        importe("100", sistema.calcularSaldoAFavorCliente(luis.id))
    }

    @Test
    fun conservaCentavosEnPagosYExcedentes() {
        sistema.registrarDeudaCliente(ana.id, BigDecimal("0.03"))
        sistema.registrarAbonoCliente(ana.id, BigDecimal("0.02"))
        importe("0.01", sistema.calcularDeudaCliente(ana.id))
        sistema.registrarAbonoCliente(ana.id, BigDecimal("0.02"))
        importe("0.01", sistema.calcularSaldoAFavorCliente(ana.id))
    }
}
