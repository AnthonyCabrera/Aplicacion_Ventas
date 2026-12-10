package com.aplicacionventas.app.data

import Cliente
import Producto
import androidx.room.withTransaction
import com.aplicacionventas.app.data.local.ClienteEntidad
import com.aplicacionventas.app.data.local.ProductoEntidad
import com.aplicacionventas.app.data.local.VentasDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface CatalogoRepositorio {
    fun observarProductos(): Flow<List<Producto>>
    fun observarClientes(): Flow<List<Cliente>>
    suspend fun guardarProducto(id: Long, nombre: String, costoCentavos: Long, precioCentavos: Long): Long
    suspend fun guardarCliente(id: Long, nombre: String, telefono: String): Long
    suspend fun cambiarActivo(id: Long, activo: Boolean)
}

/** Room ejecuta las consultas y transacciones suspendidas fuera del hilo de la interfaz. */
class RepositorioCatalogoRoom(private val base: VentasDatabase) : CatalogoRepositorio {
    private val dao = base.catalogoDao()

    override fun observarProductos(): Flow<List<Producto>> =
        dao.observarProductos().map { lista -> lista.map { it.alModelo() } }

    override fun observarClientes(): Flow<List<Cliente>> =
        dao.observarClientes().map { lista -> lista.map { it.alModelo() } }

    override suspend fun guardarProducto(
        id: Long,
        nombre: String,
        costoCentavos: Long,
        precioCentavos: Long
    ): Long {
        require(id >= 0L) { "El identificador del producto no es válido." }
        val producto = Producto(id, nombreObligatorio(nombre), costoCentavos, precioCentavos)
        return base.withTransaction {
            if (id == 0L) {
                dao.insertarProducto(
                    ProductoEntidad(
                        nombre = producto.nombre,
                        costoCompraCentavos = producto.costoCompraCentavos,
                        precioVentaCentavos = producto.precioVentaCentavos
                    )
                )
            } else {
                val actual = requireNotNull(dao.buscarProducto(id)) { "El producto ya no existe." }
                val actualizado = actual.copy(
                    nombre = producto.nombre,
                    costoCompraCentavos = producto.costoCompraCentavos,
                    precioVentaCentavos = producto.precioVentaCentavos
                )
                check(dao.actualizarProducto(actualizado) == 1) { "No se pudo actualizar el producto." }
                id
            }
        }
    }

    override suspend fun guardarCliente(id: Long, nombre: String, telefono: String): Long {
        require(id >= 0L) { "El identificador del cliente no es válido." }
        val cliente = Cliente(id, nombreObligatorio(nombre), telefono.trim())
        return base.withTransaction {
            if (id == 0L) {
                dao.insertarCliente(ClienteEntidad(nombre = cliente.nombre, telefono = cliente.telefono))
            } else {
                requireNotNull(dao.buscarCliente(id)) { "El cliente ya no existe." }
                check(dao.actualizarCliente(ClienteEntidad(id, cliente.nombre, cliente.telefono)) == 1) {
                    "No se pudo actualizar el cliente."
                }
                id
            }
        }
    }

    override suspend fun cambiarActivo(id: Long, activo: Boolean) {
        base.withTransaction {
            val actual = requireNotNull(dao.buscarProducto(id)) { "El producto ya no existe." }
            check(dao.actualizarProducto(actual.copy(activo = activo)) == 1) {
                "No se pudo cambiar el estado del producto."
            }
        }
    }

    private fun nombreObligatorio(nombre: String): String {
        val limpio = nombre.trim()
        require(limpio.isNotEmpty()) { "El nombre no puede estar vacío." }
        return limpio
    }
}
