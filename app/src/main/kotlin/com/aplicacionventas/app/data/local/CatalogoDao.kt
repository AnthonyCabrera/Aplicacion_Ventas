package com.aplicacionventas.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogoDao {
    @Query("SELECT * FROM productos ORDER BY nombre COLLATE NOCASE, id")
    fun observarProductos(): Flow<List<ProductoEntidad>>

    @Query("SELECT * FROM clientes ORDER BY nombre COLLATE NOCASE, id")
    fun observarClientes(): Flow<List<ClienteEntidad>>

    @Query("SELECT * FROM productos WHERE id = :id")
    suspend fun buscarProducto(id: Long): ProductoEntidad?

    @Query("SELECT * FROM clientes WHERE id = :id")
    suspend fun buscarCliente(id: Long): ClienteEntidad?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertarProducto(producto: ProductoEntidad): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertarCliente(cliente: ClienteEntidad): Long

    @Update
    suspend fun actualizarProducto(producto: ProductoEntidad): Int

    @Update
    suspend fun actualizarCliente(cliente: ClienteEntidad): Int
}
