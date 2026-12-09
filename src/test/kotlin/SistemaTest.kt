import java.math.BigDecimal
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SistemaTest {
    private val sistema = Sistema()
    private val fecha = LocalDateTime.of(2026, 11, 24, 10, 0)

    private fun producto(nombre: String = "Cuaderno") =
        sistema.registrarProducto(nombre, BigDecimal("20"), BigDecimal("35"))

    private fun cliente(nombre: String = "Ana") =
        sistema.registrarCliente(nombre, "5551234567")

    private fun assertImporte(esperado: String, actual: BigDecimal) {
        assertEquals(0, BigDecimal(esperado).compareTo(actual))
    }

    @Test
    fun eliminaProductosSinReutilizarIdentificadores() {
        val primero = producto()
        val segundo = producto("Agenda")
        assertTrue(sistema.eliminarProducto(primero.id))
        assertFalse(sistema.eliminarProducto(primero.id))
        assertNull(sistema.buscarProducto(primero.id))
        val tercero = producto("Carpeta")
        assertTrue(tercero.id > segundo.id)
        assertEquals(listOf(segundo, tercero), sistema.productos)
    }

    @Test
    fun buscaTodosLosProductosConNombreCoincidente() {
        val primero = producto(" Cuaderno azul ")
        val segundo = producto("Cuaderno azul")
        producto("Agenda")
        assertEquals("Cuaderno azul", primero.nombre)
        assertEquals(listOf(primero, segundo), sistema.buscarProductos(" CUADERNO "))
        assertTrue(sistema.buscarProductos("inexistente").isEmpty())
    }

    @Test
    fun rechazaAltasDeProductosInvalidosSinAlterarCatalogo() {
        assertThrows(IllegalArgumentException::class.java) { producto(" ") }
        assertThrows(IllegalArgumentException::class.java) {
            sistema.registrarProducto("X", BigDecimal("-1"), BigDecimal("35"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            sistema.registrarProducto("X", BigDecimal("20"), BigDecimal("-1"))
        }
        assertTrue(sistema.productos.isEmpty())
        assertEquals(1L, producto().id)
    }

    @Test
    fun modificaProductoYConservaElRegistroSiLaEdicionFalla() {
        val original = producto()
        val nuevo =
            sistema.modificarProducto(original.id, " Agenda ", BigDecimal("25"), BigDecimal("40"))
        assertEquals(original.id, nuevo.id)
        assertEquals("Agenda", nuevo.nombre)
        assertEquals(nuevo, sistema.buscarProducto(original.id))
        assertThrows(IllegalArgumentException::class.java) {
            sistema.modificarProducto(original.id, "Otra", BigDecimal("-1"), BigDecimal("40"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            sistema.modificarProducto(original.id, " ", BigDecimal("25"), BigDecimal("40"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            sistema.modificarProducto(999L, "Otra", BigDecimal("25"), BigDecimal("40"))
        }
        assertEquals(listOf(nuevo), sistema.productos)
    }


    @Test
    fun buscaClientesConNombresRepetidos() {
        val primero = cliente("Ana Maria")
        val segundo = cliente("Ana Maria")
        cliente("Luis")
        assertEquals(listOf(primero, segundo), sistema.buscarClientes(" ANA "))
        assertTrue(sistema.buscarClientes("inexistente").isEmpty())
    }

    @Test
    fun rechazaDatosDeClienteVaciosSinGuardarCambiosParciales() {
        assertThrows(IllegalArgumentException::class.java) { cliente(" ") }
        assertThrows(IllegalArgumentException::class.java) { sistema.registrarCliente("Ana", " ") }
        assertTrue(sistema.clientes.isEmpty())
        val original = cliente()
        assertEquals(1L, original.id)
        assertThrows(IllegalArgumentException::class.java) {
            sistema.modificarCliente(original.id, " ", "555")
        }
        assertThrows(IllegalArgumentException::class.java) {
            sistema.modificarCliente(original.id, "Maria", " ")
        }
        assertThrows(IllegalArgumentException::class.java) {
            sistema.modificarCliente(999L, "Maria", "555")
        }
        assertEquals(listOf(original), sistema.clientes)
    }

    @Test
    fun creaVentaConProductosRegistradosYCantidades() {
        val ana = cliente()
        val cuaderno = producto()
        val lapiz = sistema.registrarProducto("Lapiz", BigDecimal("2"), BigDecimal("5"))
        val venta = sistema.crearVenta(
            " Venta escolar ",
            ana.id,
            mapOf(cuaderno.id to 2, lapiz.id to 3),
            fecha
        )
        assertEquals("Venta escolar", venta.nombre)
        assertEquals(fecha, venta.fecha)
        assertEquals(ana, venta.cliente)
        assertEquals(listOf(1L, 2L), venta.detalles.map { it.id })
        assertImporte("85", venta.calcularTotal())
        assertImporte("39", venta.calcularGanancia())
        assertEquals(listOf(venta), sistema.ventas)
    }

    @Test
    fun modificarCatalogosNoReescribeVentasAnteriores() {
        val ana = cliente()
        val cuaderno = producto()
        val anterior = sistema.crearVenta("Primera", ana.id, mapOf(cuaderno.id to 2), fecha)
        sistema.modificarProducto(cuaderno.id, "Agenda", BigDecimal("30"), BigDecimal("50"))
        sistema.modificarCliente(ana.id, "Ana Maria", "999")
        val nueva = sistema.crearVenta("Segunda", ana.id, mapOf(cuaderno.id to 2), fecha)
        assertEquals("Cuaderno", anterior.detalles.single().producto.nombre)
        assertEquals("Ana", anterior.cliente.nombre)
        assertImporte("70", anterior.calcularTotal())
        assertImporte("30", anterior.calcularGanancia())
        assertEquals("Agenda", nueva.detalles.single().producto.nombre)
        assertEquals("Ana Maria", nueva.cliente.nombre)
        assertImporte("100", nueva.calcularTotal())
        assertImporte("40", nueva.calcularGanancia())
        assertEquals(listOf(anterior, nueva), sistema.ventasDeCliente(ana.id))
    }

    @Test
    fun impideEliminarRegistrosAsociadosAVentas() {
        val ana = cliente()
        val cuaderno = producto()
        sistema.crearVenta("Primera", ana.id, mapOf(cuaderno.id to 1), fecha)
        assertThrows(IllegalArgumentException::class.java) { sistema.eliminarProducto(cuaderno.id) }
        assertThrows(IllegalArgumentException::class.java) { sistema.eliminarCliente(ana.id) }
        assertEquals(cuaderno, sistema.buscarProducto(cuaderno.id))
        assertEquals(ana.copy(saldo = BigDecimal("-35")), sistema.buscarCliente(ana.id))
        assertEquals(1, sistema.ventas.size)
    }

    @Test
    fun rechazaVentasConReferenciasInexistentesSinRegistrarlas() {
        val ana = cliente()
        val cuaderno = producto()
        assertThrows(IllegalArgumentException::class.java) {
            sistema.crearVenta("Cliente desconocido", 999L, mapOf(cuaderno.id to 1), fecha)
        }
        assertThrows(IllegalArgumentException::class.java) {
            sistema.crearVenta(
                "Producto desconocido",
                ana.id,
                mapOf(cuaderno.id to 1, 999L to 1),
                fecha
            )
        }
        assertTrue(sistema.ventas.isEmpty())
        assertEquals(listOf(cuaderno), sistema.productos)
        assertEquals(listOf(ana), sistema.clientes)
    }
}

