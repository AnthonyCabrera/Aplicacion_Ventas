package com.aplicacionventas.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ProductoEntidad::class, ClienteEntidad::class],
    version = 1,
    exportSchema = true
)
abstract class VentasDatabase : RoomDatabase() {
    abstract fun catalogoDao(): CatalogoDao
}
