package com.aplicacionventas.app.data.local

import androidx.room.*

@Entity(tableName = "ventas",
    foreignKeys = [ForeignKey(entity = ClienteEntidad::class, parentColumns = ["id"], childColumns = ["clienteId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("clienteId"), Index(value = ["solicitud"], unique = true)])
data class VentaEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val solicitud: String,
    val nombre: String,
    val clienteId: Long,
    val clienteNombre: String,
    val fechaEpochMillis: Long
)

@Entity(tableName = "detalles_venta",
    foreignKeys = [
        ForeignKey(entity = VentaEntidad::class, parentColumns = ["id"], childColumns = ["ventaId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = ProductoEntidad::class, parentColumns = ["id"], childColumns = ["productoId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("ventaId"), Index("productoId")])
data class DetalleVentaEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ventaId: Long,
    val productoId: Long,
    val nombre: String,
    val cantidad: Int,
    val costoCentavos: Long,
    val precioCentavos: Long
)

@Entity(tableName = "pagos",
    foreignKeys = [ForeignKey(entity = VentaEntidad::class, parentColumns = ["id"], childColumns = ["ventaId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("ventaId")])
data class PagoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ventaId: Long,
    val importeCentavos: Long,
    val fechaEpochMillis: Long,
    @ColumnInfo(defaultValue = "'EFECTIVO'") val origen: String = "EFECTIVO"
)

data class VentaCompleta(
    @Embedded val venta: VentaEntidad,
    @Relation(parentColumn = "id", entityColumn = "ventaId") val detalles: List<DetalleVentaEntidad>,
    @Relation(parentColumn = "id", entityColumn = "ventaId") val pagos: List<PagoEntidad>
)
