package com.aplicacionventas.app.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface CuentasDao {
    @Transaction
    @Query("SELECT * FROM clientes ORDER BY nombre COLLATE NOCASE, id")
    fun observar(): Flow<List<CuentaCompleta>>

    @Transaction
    @Query("SELECT * FROM ventas WHERE id = :id")
    suspend fun venta(id: Long): VentaCompleta?

    @Query("SELECT * FROM movimientos_cuenta WHERE clienteId = :clienteId ORDER BY id")
    suspend fun movimientos(clienteId: Long): List<MovimientoCuentaEntidad>

    @Query("SELECT * FROM movimientos_cuenta WHERE solicitud = :clave")
    suspend fun porSolicitud(clave: String): MovimientoCuentaEntidad?

    @Insert
    suspend fun insertar(movimiento: MovimientoCuentaEntidad)
}
