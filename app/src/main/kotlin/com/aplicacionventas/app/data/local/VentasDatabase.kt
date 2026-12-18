package com.aplicacionventas.app.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ProductoEntidad::class, ClienteEntidad::class, VentaEntidad::class, DetalleVentaEntidad::class, PagoEntidad::class, MovimientoCuentaEntidad::class],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
    exportSchema = true
)
abstract class VentasDatabase : RoomDatabase() {
    abstract fun exportacionDao(): ExportacionDao
    abstract fun cuentasDao(): CuentasDao
    abstract fun ventasDao(): VentasDao
    abstract fun catalogoDao(): CatalogoDao
}
