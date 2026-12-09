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

    val clientes: List<Cliente>
        get() = clientesInternos.values.toList()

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

    fun buscarCliente(id: Long): Cliente? = clientesInternos[id]

    fun buscarClientes(nombre: String): List<Cliente> {
        val consulta = textoObligatorio(nombre, "El nombre a buscar")
        return clientesInternos.values.filter { it.nombre.contains(consulta, ignoreCase = true) }
    }

    fun modificarCliente(id: Long, nombre: String, telefono: String): Cliente {
        val actual = requireNotNull(buscarCliente(id)) { "No existe el cliente con id $id." }
        val actualizado = actual.copy(
            nombre = textoObligatorio(nombre, "El nombre del cliente"),
            telefono = textoObligatorio(telefono, "El teléfono")
        )
        clientesInternos[id] = actualizado
        return actualizado
    }

    fun eliminarCliente(id: Long): Boolean {
        if (id !in clientesInternos) return false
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

    private fun textoObligatorio(texto: String, campo: String): String {
        val limpio = texto.trim()
        require(limpio.isNotEmpty()) { "$campo no puede estar vacío." }
        return limpio
    }
}
