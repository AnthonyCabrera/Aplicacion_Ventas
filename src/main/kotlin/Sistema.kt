import java.time.LocalDateTime

/**
 * Administra productos, clientes y ventas en memoria. Todos los importes usan centavos.
 * Los identificadores son locales a esta instancia y no se reutilizan al eliminar registros.
 */
class Sistema {
    private val productosInternos = linkedMapOf<Long, Producto>()
    private val clientesInternos = linkedMapOf<Long, Cliente>()
    private val ventasInternas = mutableListOf<Venta>()
    private var siguienteIdProducto = 1L
    private var siguienteIdCliente = 1L

    val productos: List<Producto>
        get() = productosInternos.values.toList()

    // Las consultas devuelven una instantánea del saldo actual, incluidas las ventas pendientes.
    val clientes: List<Cliente>
        get() = clientesInternos.values.map { clienteConSaldoActual(it) }

    // Copia de la lista; cada Venta sigue ofreciendo sus operaciones de productos y pagos.
    val ventas: List<Venta>
        get() = ventasInternas.toList()

    fun registrarProducto(nombre: String, costoCompraCentavos: Long, precioVentaCentavos: Long): Producto {
        val producto = Producto(
            id = siguienteIdProducto,
            nombre = textoObligatorio(nombre, "El nombre del producto"),
            costoCompraCentavos = costoCompraCentavos,
            precioVentaCentavos = precioVentaCentavos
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
        costoCompraCentavos: Long,
        precioVentaCentavos: Long
    ): Producto {
        val actual = requireNotNull(buscarProducto(id)) { "No existe el producto con id $id." }
        val actualizado = actual.copy(
            nombre = textoObligatorio(nombre, "El nombre del producto"),
            costoCompraCentavos = costoCompraCentavos,
            precioVentaCentavos = precioVentaCentavos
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
        val resultado = clienteConSaldoActual(actualizado)
        clientesInternos[id] = actualizado
        return resultado
    }

    fun eliminarCliente(id: Long): Boolean {
        val cliente = buscarCliente(id) ?: return false
        require(cliente.saldoCentavos == 0L) { "No se puede eliminar un cliente con deuda o saldo a favor." }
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
        // Validamos el saldo final antes de registrar la venta o consumir el crédito.
        val saldoFinal = Dinero.restarCentavos(cliente.saldoCentavos, venta.calcularTotal())
        require(saldoFinal != Long.MIN_VALUE) { "La deuda del cliente excede el rango de Long." }
        val cuenta = clientesInternos.getValue(idCliente)
        val creditoAplicado = cuenta.saldoAFavorCentavos.coerceAtMost(venta.calcularTotal())
        val cuentaActualizada = cuenta.copy(
            saldoCentavos = Dinero.restarCentavos(cuenta.saldoCentavos, creditoAplicado)
        )
        if (creditoAplicado > 0L) {
            venta.registrarPago(creditoAplicado)
        }
        venta.validarCambiosDeSaldo { nuevoPendiente ->
            clienteConSaldoActual(clientesInternos.getValue(idCliente), venta, nuevoPendiente)
        }
        clientesInternos[idCliente] = cuentaActualizada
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
    fun registrarDeudaCliente(idCliente: Long, montoCentavos: Long): Cliente {
        val cuenta = requireNotNull(clientesInternos[idCliente]) {
            "No existe el cliente con id $idCliente."
        }
        require(montoCentavos > 0L) { "El monto de la deuda debe ser mayor que cero." }
        val actualizada = cuenta.copy(
            saldoCentavos = Dinero.restarCentavos(cuenta.saldoCentavos, montoCentavos)
        )
        val resultado = clienteConSaldoActual(actualizada)
        clientesInternos[idCliente] = actualizada
        return resultado
    }

    /**
     * Cubre primero la deuda adicional y luego las ventas en orden de registro.
     * El excedente queda como saldo a favor para las siguientes ventas.
     */
    fun registrarAbonoCliente(idCliente: Long, montoCentavos: Long): Cliente {
        val cuenta = requireNotNull(clientesInternos[idCliente]) {
            "No existe el cliente con id $idCliente."
        }
        require(montoCentavos > 0L) { "El monto del abono debe ser mayor que cero." }
        val clienteActual = clienteConSaldoActual(cuenta)
        val resultado = clienteActual.copy(
            saldoCentavos = Dinero.sumarCentavos(clienteActual.saldoCentavos, montoCentavos)
        )
        val pagoDeuda = cuenta.deudaCentavos.coerceAtMost(montoCentavos)
        var disponible = Dinero.restarCentavos(montoCentavos, pagoDeuda)
        val pagosPorVenta = mutableListOf<Pair<Venta, Long>>()
        for (venta in ventasInternas.filter { it.cliente.id == idCliente }) {
            val pago = disponible.coerceAtMost(venta.calcularSaldoPendiente())
            if (pago > 0L) {
                pagosPorVenta.add(venta to pago)
                disponible = Dinero.restarCentavos(disponible, pago)
            }
            if (disponible == 0L) break
        }
        // El plan completo debe ser válido antes de registrar el primer pago.
        val cuentaActualizada = cuenta.copy(
            saldoCentavos = Dinero.sumarCentavos(
                Dinero.sumarCentavos(cuenta.saldoCentavos, pagoDeuda), disponible
            )
        )
        for ((venta, pago) in pagosPorVenta) venta.registrarPago(pago)
        clientesInternos[idCliente] = cuentaActualizada
        return resultado
    }

    fun calcularDeudaCliente(idCliente: Long): Long =
        requireNotNull(buscarCliente(idCliente)) { "No existe el cliente con id $idCliente." }.deudaCentavos

    fun calcularSaldoAFavorCliente(idCliente: Long): Long =
        requireNotNull(buscarCliente(idCliente)) { "No existe el cliente con id $idCliente." }.saldoAFavorCentavos

    private fun clienteConSaldoActual(
        cuenta: Cliente,
        ventaModificada: Venta? = null,
        nuevoPendiente: Long = 0L
    ): Cliente {
        // Restar desde el saldo disponible permite compensar crédito sin sumar deudas fuera de rango.
        val saldo = ventasInternas.filter { it.cliente.id == cuenta.id }
            .fold(cuenta.saldoCentavos) { acumulado, venta ->
                val pendiente = if (venta === ventaModificada) nuevoPendiente else venta.calcularSaldoPendiente()
                Dinero.restarCentavos(acumulado, pendiente)
            }
        return cuenta.copy(saldoCentavos = saldo)
    }

    private fun textoObligatorio(texto: String, campo: String): String {
        val limpio = texto.trim()
        require(limpio.isNotEmpty()) { "$campo no puede estar vacío." }
        return limpio
    }
}
