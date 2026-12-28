package com.aplicacionventas.app.data.personal

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cuentas")
data class CuentaPersonal(
    @PrimaryKey val id: String,
    val nombre: String,
    val tipo: String,
    val deudaInicial: Long = 0,
    val fechaPago: String = ""
)

@Entity(tableName = "movimientos", foreignKeys = [
    ForeignKey(entity = CuentaPersonal::class, parentColumns = ["id"], childColumns = ["cuentaId"],
        onDelete = ForeignKey.RESTRICT)
], indices = [Index("cuentaId")])
data class MovimientoPersonal(
    @PrimaryKey val id: String,
    val tipo: String,
    val concepto: String,
    val importe: Long,
    val fecha: String,
    val cuentaId: String? = null
)

@Dao
interface PersonalDao {
    @Query("SELECT (SELECT COUNT(*) FROM cuentas) + (SELECT COUNT(*) FROM movimientos)")
    fun cambios(): Flow<Long>
    @Query("SELECT * FROM cuentas ORDER BY nombre, id")
    suspend fun cuentas(): List<CuentaPersonal>
    @Query("SELECT * FROM movimientos ORDER BY fecha, id")
    suspend fun movimientos(): List<MovimientoPersonal>
    @Insert suspend fun insertar(cuenta: CuentaPersonal)
    @Insert suspend fun insertar(movimiento: MovimientoPersonal)
    @Query("UPDATE cuentas SET fechaPago = :fecha WHERE id = :id")
    suspend fun fecha(id: String, fecha: String)
}

@Database(entities = [CuentaPersonal::class, MovimientoPersonal::class], version = 1, exportSchema = true)
abstract class PersonalDatabase : RoomDatabase() {
    abstract fun dao(): PersonalDao
}
