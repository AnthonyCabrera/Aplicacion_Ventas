package com.aplicacionventas.app.data.local

import Producto
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "productos")
data class ProductoEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val nombre: String,
    val costoCompraCentavos: Long,
    val precioVentaCentavos: Long,
    val activo: Boolean = true
) {
    fun alModelo(): Producto = Producto(id, nombre, costoCompraCentavos, precioVentaCentavos, activo)
}
