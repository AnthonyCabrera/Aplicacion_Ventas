import java.math.BigDecimal
import java.time.LocalDateTime

/**
 * Administra productos, clientes y ventas en memoria.
 * Los identificadores son locales a esta instancia y no se reutilizan al eliminar registros.
 */
class Sistema {
    private val productosInternos = linkedMapOf<Long, Producto>()
    private val clientesInternos = linkedMapOf<Long, Cliente>()
    private val ventasInternas = mutableListOf<Venta>()
    private var siguienteIdProducto = 1L
    private var siguienteIdCliente =1L

    val productos: List<Producto>
        get() = productosInternos.values.toList()

    // Las consultas devuelven una instantánea del saldo actual, incluidas las ventas pendientes.
    val clientes: List<Cliente>
        get() = clientesInternos.values.map { clienteConSaldoActual(it) }

    // Copia de la lista; cada Venta sigue ofreciendo sus operaciones de productos y pagos.
    val ventas: List<Venta>
        get() = ventasInternas.toList()

    fun registrarProducto(nombre: String, costoCompra: BigDecimal, precioVenta: BigDecimal): Producto {
        val producto = Producto(
            id = siguienteIdProducto,
            nombre = textoObligatorio(nombre, "El nombre del producto"),
            costoCompra = costoCompra,
            precioVenta = precioVenta
        )
        productosInternos[producto.id] = producto
        siguienteIdProducto++
        return producto
    }

    fun buscarProducto(id: Long): Producto? = productosInternos[id]

    /** Devuelve todas las coincidencias parciales, sin distinguir mayúsculas. */
    fun buscarProductos(nombre: String): List<Producto> {
        val consulta = textoObligatorio(nombre, "El nombre a buscar")
        return productosInternos.values.filter { it.nombre.contains(consulta, ignoreCase = true) }
    }

    fun modificarProducto(
        id: Long,
        nombre: String,
        costoCompra: BigDecimal,
        precioVenta: BigDecimal
    ): Producto {
        val actual = requireNotNull(buscarProducto(id)) { "No existe el producto con id $id." }
        val actualizado = actual.copy(
            nombre = textoObligatorio(nombre, "El nombre del producto"),
            costoCompra = costoCompra,
            precioVenta = precioVenta
        )
        productosInternos[id] = actualizado
        return actualizado
    }

    /** Devuelve false si no existe. Rechaza eliminar un producto asociado a una venta. */
    fun eliminarProducto(id: Long): Boolean {
        if (id !in productosInternos) return false
        require(ventasInternas.none { venta -> venta.detalles.any { it.producto.id == id } }) {
            "No se puede eliminar un producto asociado a una venta."
        }
        return productosInternos.remove(id) != null
    }

    fun registrarCliente(nombre: String, telefono: String): Cliente {
        val cliente = Cliente(
            id = siguienteIdCliente,
            nombre = textoObligatorio(nombre, "El nombre del cliente"),
            telefono = textoObligatorio(telefono, "El teléfono")
        )
        clientesInternos[cliente.id] = cliente
        siguienteIdCliente++
        return cliente
    }

    fun buscarCliente(id: Long): Cliente? = clientesInternos[id]?.let { clienteConSaldoActual(it) }

    fun buscarClientes(nombre: String): List<Cliente> {
        val consulta = textoObligatorio(nombre, "El nombre a buscar")
        return clientes.filter { it.nombre.contains(consulta, ignoreCase = true) }
    }

    fun modificarCliente(id: Long, nombre: String, telefono: String): Cliente {
        val actual = requireNotNull(clientesInternos[id]) { "No existe el cliente con id $id." }
        val actualizado = actual.copy(
            nombre = textoObligatorio(nombre, "El nombre del cliente"),
            telefono = textoObligatorio(telefono, "El teléfono")
        )
        clientesInternos[id] = actualizado
        return clienteConSaldoActual(actualizado)
    }

    fun eliminarCliente(id: Long): Boolean {
        val cliente = buscarCliente(id) ?: return false
        require(cliente.saldo.signum() == 0) { "No se puede eliminar un cliente con deuda o saldo a favor." }
        require(ventasInternas.none { it.cliente.id == id }) {
            "No se puede eliminar un cliente asociado a una venta."
        }
        return clientesInternos.remove(id) != null
    }

    /**
     * Cada entrada de cantidadesPorProducto relaciona un id de producto con su cantidad.
     * Se registra la venta solamente después de validar todos sus detalles.
     * Los datos del cliente y los productos se conservan como estaban al crear la venta.
     */
    fun crearVenta(
        nombre: String,
        idCliente: Long,
        cantidadesPorProducto: Map<Long, Int>,
        fecha: LocalDateTime = LocalDateTime.now()
    ): Venta {
        val nombreVenta = textoObligatorio(nombre, "El nombre de la venta")
        val cliente = requireNotNull(buscarCliente(idCliente)) {
            "No existe el cliente con id $idCliente."
        }
        require(cantidadesPorProducto.isNotEmpty()) { "La venta debe contener al menos un producto." }

        val detalles = cantidadesPorProducto.entries.mapIndexed { indice, entrada ->
            val producto = requireNotNull(buscarProducto(entrada.key)) {
                "No existe el producto con id ${entrada.key}."
            }
            DetalleVenta(id = indice.toLong() + 1L, producto = producto, cantidad = entrada.value)
        }
        val venta = Venta(nombreVenta, fecha, cliente, detalles)
        // El crédito disponible se aplica como pago, sin permitir sobrepagar la venta.
        val cuenta = clientesInternos.getValue(idCliente)
        val creditoAplicado = cuenta.saldoAFavor.min(venta.calcularTotal())
        if (creditoAplicado > BigDecimal.ZERO) {
            venta.registrarPago(creditoAplicado)
            clientesInternos[idCliente] = cuenta.copy(saldo = cuenta.saldo - creditoAplicado)
        }
        ventasInternas.add(venta)
        return venta
    }

    fun buscarVentas(nombre: String): List<Venta> {
        val consulta = textoObligatorio(nombre, "El nombre a buscar")
        return ventasInternas.filter { it.nombre.contains(consulta, ignoreCase = true) }
    }

    fun ventasDeCliente(idCliente: Long): List<Venta> {
        requireNotNull(buscarCliente(idCliente)) { "No existe el cliente con id $idCliente." }
        return ventasInternas.filter { it.cliente.id == idCliente }
    }

    /**
     * Registra una deuda adicional (por ejemplo, una deuda anterior al uso del sistema).
     * Primero consume cualquier saldo a favor disponible.
     */
    fun registrarDeudaCliente(idCliente: Long, monto: BigDecimal): Cliente {
        val cuenta = requireNotNull(clientesInternos[idCliente]) {
            "No existe el cliente con id $idCliente."
        }
        require(monto > BigDecimal.ZERO) { "El monto de la deuda debe ser mayor que cero." }
        clientesInternos[idCliente] = cuenta.copy(saldo = cuenta.saldo - monto)
        return requireNotNull(buscarCliente(idCliente))
    }

    /**
     * Cubre primero la deuda adicional y luego las ventas en orden de registro.
     * El excedente queda como saldo a favor para las siguientes ventas.
     */
    fun registrarAbonoCliente(idCliente: Long, monto: BigDecimal): Cliente {
        val cuenta = requireNotNull(clientesInternos[idCliente]) {
            "No existe el cliente con id $idCliente."
        }
        require(monto > BigDecimal.ZERO) { "El monto del abono debe ser mayor que cero." }
        val pagoDeuda = cuenta.deuda.min(monto)
        var disponible = monto - pagoDeuda
        for (venta in ventasInternas.filter { it.cliente.id == idCliente }) {
            val pago = disponible.min(venta.calcularSaldoPendiente())
            if (pago > BigDecimal.ZERO) {
                venta.registrarPago(pago)
                disponible -= pago
            }
            if (disponible.signum() == 0) break
        }
        clientesInternos[idCliente] = cuenta.copy(saldo = cuenta.saldo + pagoDeuda + disponible)
        return requireNotNull(buscarCliente(idCliente))
    }

    fun calcularDeudaCliente(idCliente: Long): BigDecimal =
        requireNotNull(buscarCliente(idCliente)) { "No existe el cliente con id $idCliente." }.deuda

    fun calcularSaldoAFavorCliente(idCliente: Long): BigDecimal =
        requireNotNull(buscarCliente(idCliente)) { "No existe el cliente con id $idCliente." }.saldoAFavor

    private fun clienteConSaldoActual(cuenta: Cliente): Cliente {
        val pendiente = ventasInternas.filter { it.cliente.id == cuenta.id }
            .fold(BigDecimal.ZERO) { total, venta -> total + venta.calcularSaldoPendiente() }
        return cuenta.copy(saldo = cuenta.saldo - pendiente)
    }

    private fun textoObligatorio(texto: String, campo: String): String {
        val limpio = texto.trim()
        require(limpio.isNotEmpty()) { "$campo no puede estar vacío." }
        return limpio
    }
}
