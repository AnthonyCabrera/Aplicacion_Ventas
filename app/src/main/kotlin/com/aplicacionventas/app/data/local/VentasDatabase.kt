package com.aplicacionventas.app.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ProductoEntidad::class, ClienteEntidad::class, VentaEntidad::class, DetalleVentaEntidad::class, PagoEntidad::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
    exportSchema = true
)
abstract class VentasDatabase : RoomDatabase() {
    abstract fun ventasDao(): VentasDao
    abstract fun catalogoDao(): CatalogoDao
}
