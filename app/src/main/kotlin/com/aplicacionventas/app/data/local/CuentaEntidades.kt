package com.aplicacionventas.app.data.local

import androidx.room.*

/** Registro inmutable de cada abono: conserva intención, crédito y resultado para reintentos. */
@Entity(tableName = "movimientos_cuenta",
    foreignKeys = [
        ForeignKey(entity = ClienteEntidad::class, parentColumns = ["id"], childColumns = ["clienteId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = VentaEntidad::class, parentColumns = ["id"], childColumns = ["ventaId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("clienteId"), Index("ventaId"), Index(value = ["solicitud"], unique = true)])
data class MovimientoCuentaEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val solicitud: String,
    val clienteId: Long,
    val ventaId: Long,
    val origen: String,
    val importeCentavos: Long,
    val guardarExcedente: Boolean,
    val aplicadoCentavos: Long,
    val variacionCreditoCentavos: Long,
    val creditoPosteriorCentavos: Long,
    val pendientePosteriorCentavos: Long,
    val fechaEpochMillis: Long
)

data class CuentaCompleta(
    @Embedded val cliente: ClienteEntidad,
    @Relation(parentColumn = "id", entityColumn = "clienteId", entity = VentaEntidad::class)
    val ventas: List<VentaCompleta>,
    @Relation(parentColumn = "id", entityColumn = "clienteId")
    val movimientos: List<MovimientoCuentaEntidad>
)
