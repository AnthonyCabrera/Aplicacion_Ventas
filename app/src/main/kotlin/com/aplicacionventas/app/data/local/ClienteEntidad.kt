package com.aplicacionventas.app.data.local

import Cliente
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "clientes")
data class ClienteEntidad(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val nombre: String,
    val telefono: String = ""
) {
    // El saldo se derivará de ventas y pagos; no se guarda un saldo duplicado en el catálogo.
    fun alModelo(): Cliente = Cliente(id, nombre, telefono)
}
