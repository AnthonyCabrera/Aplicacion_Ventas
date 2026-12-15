package com.aplicacionventas.app.data.local

import androidx.room.*

@Dao
interface VentasDao {
    @Insert suspend fun insertarVenta(venta: VentaEntidad): Long
    @Insert suspend fun insertarDetalles(detalles: List<DetalleVentaEntidad>)
    @Insert suspend fun insertarPago(pago: PagoEntidad)
    @Transaction
    @Query("SELECT * FROM ventas WHERE solicitud = :solicitud")
    suspend fun porSolicitud(solicitud: String): VentaCompleta?
    @Transaction
    @Query("SELECT * FROM ventas ORDER BY id")
    suspend fun todas(): List<VentaCompleta>
}
