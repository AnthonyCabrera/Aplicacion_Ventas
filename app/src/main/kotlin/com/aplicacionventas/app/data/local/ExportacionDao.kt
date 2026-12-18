package com.aplicacionventas.app.data.local

import androidx.room.Dao
import androidx.room.Query

@Dao
interface ExportacionDao {
    @Query("SELECT (SELECT COUNT(*) FROM productos) + (SELECT COUNT(*) FROM clientes) + (SELECT COUNT(*) FROM ventas) + (SELECT COUNT(*) FROM detalles_venta) + (SELECT COUNT(*) FROM pagos) + (SELECT COUNT(*) FROM movimientos_cuenta)")
    suspend fun contarRegistros(): Long

    @Query("SELECT * FROM productos ORDER BY id")
    suspend fun productos(): List<ProductoEntidad>
    @Query("SELECT * FROM clientes ORDER BY id")
    suspend fun clientes(): List<ClienteEntidad>
    @Query("SELECT * FROM ventas ORDER BY id")
    suspend fun ventas(): List<VentaEntidad>
    @Query("SELECT * FROM detalles_venta ORDER BY id")
    suspend fun detalles(): List<DetalleVentaEntidad>
    @Query("SELECT * FROM pagos ORDER BY id")
    suspend fun pagos(): List<PagoEntidad>
    @Query("SELECT * FROM movimientos_cuenta ORDER BY id")
    suspend fun movimientos(): List<MovimientoCuentaEntidad>
}
