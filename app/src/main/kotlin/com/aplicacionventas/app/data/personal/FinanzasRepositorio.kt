package com.aplicacionventas.app.data.personal

import Dinero
import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn

enum class TipoCuenta(val texto: String) { TARJETA("Tarjeta de crédito"), EFECTIVO("Deuda en efectivo"), INVERSION("Inversión") }
enum class TipoMovimiento(val texto: String) {
    INGRESO("Ingreso"), PASIVO("Ingreso pasivo"), GASTO("Gasto en efectivo"),
    CARGO("Gasto a crédito"), PAGO("Pago de deuda"), APORTE("Aportación"),
    RETIRO("Retiro de capital"), INICIAL("Saldo inicial")
}
data class SaldoPersonal(val cuenta: CuentaPersonal, val saldo: Long)
data class ResumenPersonal(
    val cuentas: List<SaldoPersonal>, val movimientos: List<MovimientoPersonal>,
    val ingresos: Long, val pasivos: Long, val gastos: Long, val pagos: Long,
    val disponible: Long, val deuda: Long, val invertido: Long, val balance: Long
)

/** El pago baja efectivo y deuda; no vuelve a registrar el gasto financiado. */
fun calcularFinanzas(cuentas: List<CuentaPersonal>, movimientos: List<MovimientoPersonal>): ResumenPersonal {
    fun sumar(a: Long, b: Long) = Dinero.sumarCentavos(a, b)
    fun restar(a: Long, b: Long) = Dinero.restarCentavos(a, b)
    var ingresos = 0L; var pasivos = 0L; var gastos = 0L; var pagos = 0L; var efectivo = 0L
    val porId = cuentas.associateBy { it.id }
    val saldos = cuentas.associate { it.id to it.deudaInicial }.toMutableMap()
    cuentas.forEach { require(it.deudaInicial >= 0); TipoCuenta.valueOf(it.tipo) }
    movimientos.forEach { m ->
        require(m.importe > 0)
        val cuenta = m.cuentaId?.let { requireNotNull(porId[it]) }
        fun modificarSaldo(delta: Long) {
            requireNotNull(cuenta)
            saldos[cuenta.id] = sumar(saldos.getValue(cuenta.id), delta)
        }
        when (TipoMovimiento.valueOf(m.tipo)) {
            TipoMovimiento.INGRESO, TipoMovimiento.PASIVO -> {
                require(cuenta == null || (m.tipo == TipoMovimiento.PASIVO.name && cuenta.tipo == TipoCuenta.INVERSION.name))
                ingresos = sumar(ingresos, m.importe)
                if (m.tipo == TipoMovimiento.PASIVO.name) pasivos = sumar(pasivos, m.importe)
                efectivo = sumar(efectivo, m.importe)
            }
            TipoMovimiento.INICIAL -> { require(cuenta == null); efectivo = sumar(efectivo, m.importe) }
            TipoMovimiento.GASTO -> { require(cuenta == null); gastos = sumar(gastos, m.importe); efectivo = restar(efectivo, m.importe) }
            TipoMovimiento.CARGO -> {
                require(cuenta != null && cuenta.tipo != TipoCuenta.INVERSION.name)
                modificarSaldo(m.importe); gastos = sumar(gastos, m.importe)
            }
            TipoMovimiento.PAGO -> {
                require(cuenta != null && cuenta.tipo != TipoCuenta.INVERSION.name)
                modificarSaldo(-m.importe); pagos = sumar(pagos, m.importe); efectivo = restar(efectivo, m.importe)
            }
            TipoMovimiento.APORTE -> {
                require(cuenta?.tipo == TipoCuenta.INVERSION.name)
                modificarSaldo(m.importe); efectivo = restar(efectivo, m.importe)
            }
            TipoMovimiento.RETIRO -> {
                require(cuenta?.tipo == TipoCuenta.INVERSION.name)
                modificarSaldo(-m.importe); efectivo = sumar(efectivo, m.importe)
            }
        }
    }
    require(movimientos.count { it.tipo == TipoMovimiento.INICIAL.name } <= 1) { "El saldo inicial ya está registrado." }
    val actuales = cuentas.map { SaldoPersonal(it, saldos.getValue(it.id).also { s -> require(s >= 0) { "El importe supera el saldo." } }) }
    val deuda = actuales.filter { it.cuenta.tipo != TipoCuenta.INVERSION.name }.fold(0L) { a, c -> sumar(a, c.saldo) }
    val capital = actuales.filter { it.cuenta.tipo == TipoCuenta.INVERSION.name }.fold(0L) { a, c -> sumar(a, c.saldo) }
    return ResumenPersonal(actuales, movimientos.sortedWith(compareByDescending<MovimientoPersonal> { it.fecha }.thenBy { it.id }),
        ingresos, pasivos, gastos, pagos, efectivo, deuda, capital, restar(efectivo, deuda))
}

@Singleton
class FinanzasRepositorio @Inject constructor(@param:ApplicationContext contexto: Context) {
    private val base = Room.databaseBuilder(contexto, PersonalDatabase::class.java, "finanzas_personales.db").build()
    private val dao = base.dao()
    fun observar() = dao.cambios().map {
        base.withTransaction { calcularFinanzas(dao.cuentas(), dao.movimientos()) }
    }.flowOn(Dispatchers.IO)

    suspend fun cuenta(nueva: CuentaPersonal) = base.withTransaction {
        val cuentas = dao.cuentas()
        cuentas.find { it.id == nueva.id }?.let {
            require(it == nueva) { "La referencia ya existe." }
            return@withTransaction
        }
        require(nueva.id.isNotBlank() && nueva.nombre.isNotBlank() && nueva.nombre.length <= 80) { "Escribe un nombre de hasta 80 caracteres." }
        val tipo = TipoCuenta.valueOf(nueva.tipo)
        require(nueva.deudaInicial >= 0)
        if (tipo == TipoCuenta.INVERSION) require(nueva.deudaInicial == 0L && nueva.fechaPago.isEmpty())
        else validarFecha(nueva.fechaPago, obligatoria = tipo == TipoCuenta.TARJETA)
        calcularFinanzas(cuentas + nueva, dao.movimientos())
        dao.insertar(nueva)
    }

    suspend fun movimiento(nuevo: MovimientoPersonal) = base.withTransaction {
        val movimientos = dao.movimientos()
        movimientos.find { it.id == nuevo.id }?.let {
            require(it == nuevo) { "La referencia ya corresponde a otro movimiento." }
            return@withTransaction
        }
        require(nuevo.id.isNotBlank() && nuevo.concepto.isNotBlank() && nuevo.concepto.length <= 120) { "Escribe un concepto de hasta 120 caracteres." }
        require(nuevo.importe > 0) { "El importe debe ser mayor que cero." }
        validarFecha(nuevo.fecha, obligatoria = true)
        require(!LocalDate.parse(nuevo.fecha).isAfter(LocalDate.now())) { "Registra solo movimientos realizados." }
        val cuentas = dao.cuentas()
        val actual = calcularFinanzas(cuentas, movimientos)
        if (nuevo.tipo == TipoMovimiento.PAGO.name || nuevo.tipo == TipoMovimiento.RETIRO.name) {
            val saldo = requireNotNull(actual.cuentas.find { it.cuenta.id == nuevo.cuentaId }) { "Selecciona una cuenta." }
            require(nuevo.importe <= saldo.saldo) { "El importe supera el saldo actual." }
        }
        calcularFinanzas(cuentas, movimientos + nuevo)
        dao.insertar(nuevo)
    }

    suspend fun fecha(id: String, fecha: String) = base.withTransaction {
        val cuenta = requireNotNull(dao.cuentas().find { it.id == id }) { "No existe la cuenta." }
        require(cuenta.tipo != TipoCuenta.INVERSION.name)
        validarFecha(fecha, obligatoria = cuenta.tipo == TipoCuenta.TARJETA.name)
        dao.fecha(id, fecha)
    }

    private fun validarFecha(fecha: String, obligatoria: Boolean) {
        if (fecha.isEmpty() && !obligatoria) return
        require(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}").matches(fecha)) { "Usa una fecha AAAA-MM-DD." }
        try { LocalDate.parse(fecha) } catch (_: Exception) { throw IllegalArgumentException("La fecha no es válida.") }
    }
}
