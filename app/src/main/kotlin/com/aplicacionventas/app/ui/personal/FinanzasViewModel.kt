package com.aplicacionventas.app.ui.personal

import Dinero
import android.os.Bundle
import androidx.lifecycle.*
import com.aplicacionventas.app.data.personal.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class EstadoPersonal(val datos: ResumenPersonal? = null, val error: String? = null)
data class FormularioPersonal(
    val accion: String = "", val tipo: String = "", val cuenta: String? = null,
    val nombre: String = "", val importe: String = "", val fecha: String = "",
    val id: String = UUID.randomUUID().toString(), val enviado: Boolean = false,
    val guardando: Boolean = false, val descartar: Boolean = false, val error: String? = null
)

@HiltViewModel
class FinanzasViewModel @Inject constructor(
    private val repo: FinanzasRepositorio, private val saved: SavedStateHandle
) : ViewModel() {
    private val revision = MutableStateFlow(0)
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val estado = revision.flatMapLatest {
        repo.observar().map { EstadoPersonal(it) }.onStart { emit(EstadoPersonal()) }
            .catch { emit(EstadoPersonal(error = "No se pudieron leer las finanzas. Reintenta.")) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoPersonal())
    private val mutable = MutableStateFlow(saved.get<Bundle>("formularioPersonal")?.let { b ->
        FormularioPersonal(b.getString("accion", ""), b.getString("tipo", ""), b.getString("cuenta"),
            b.getString("nombre", ""), b.getString("importe", ""), b.getString("fecha", ""),
            b.getString("id") ?: UUID.randomUUID().toString(), b.getBoolean("enviado"))
    } ?: FormularioPersonal())
    val formulario = mutable.asStateFlow()
    private fun actualizar(f: FormularioPersonal) {
        mutable.value = f
        saved["formularioPersonal"] = Bundle().apply {
            putString("accion", f.accion); putString("tipo", f.tipo); putString("cuenta", f.cuenta)
            putString("nombre", f.nombre); putString("importe", f.importe); putString("fecha", f.fecha)
            putString("id", f.id); putBoolean("enviado", f.enviado)
        }
    }
    fun nuevaCuenta(tipo: TipoCuenta) {
        if (mutable.value.accion.isNotEmpty()) return
        actualizar(FormularioPersonal(accion = "cuenta", tipo = tipo.name,
            importe = "0", fecha = if (tipo == TipoCuenta.TARJETA) LocalDate.now().toString() else ""))
    }
    fun movimiento(tipo: TipoMovimiento, cuenta: String? = null) {
        if (mutable.value.accion.isNotEmpty()) return
        actualizar(FormularioPersonal(accion = "movimiento", tipo = tipo.name, cuenta = cuenta,
            fecha = LocalDate.now().toString()))
    }
    fun fecha(cuenta: CuentaPersonal) {
        if (mutable.value.accion.isNotEmpty()) return
        actualizar(FormularioPersonal(accion = "fecha", cuenta = cuenta.id, nombre = cuenta.nombre, fecha = cuenta.fechaPago))
    }
    fun editar(cambio: (FormularioPersonal) -> FormularioPersonal) {
        val f = mutable.value
        if (!f.guardando && !f.enviado) actualizar(cambio(f).copy(error = null))
    }
    fun cerrar() {
        val f = mutable.value
        if (f.guardando) return
        if (f.enviado) actualizar(f.copy(error = "Reintenta para confirmar el resultado."))
        else actualizar(f.copy(descartar = true))
    }
    fun continuar() { actualizar(mutable.value.copy(descartar = false)) }
    fun descartar() { if (!mutable.value.enviado && !mutable.value.guardando) actualizar(FormularioPersonal()) }
    fun reintentar() { revision.value++ }
    fun guardar() {
        val f = mutable.value
        if (f.guardando || f.accion.isEmpty()) return
        val importe = try {
            if (f.accion == "fecha" || (f.accion == "cuenta" && f.tipo == TipoCuenta.INVERSION.name)) 0L
            else Dinero.textoACentavos(f.importe)
        } catch (e: IllegalArgumentException) { actualizar(f.copy(error = e.message)); return }
        actualizar(f.copy(guardando = true, enviado = true, error = null))
        viewModelScope.launch {
            try {
                when (f.accion) {
                    "cuenta" -> repo.cuenta(CuentaPersonal(f.id, f.nombre.trim(), f.tipo, importe, f.fecha.trim()))
                    "fecha" -> repo.fecha(requireNotNull(f.cuenta), f.fecha.trim())
                    else -> repo.movimiento(MovimientoPersonal(f.id, f.tipo, f.nombre.trim(), importe, f.fecha.trim(), f.cuenta))
                }
                actualizar(FormularioPersonal())
            } catch (e: CancellationException) { throw e }
            catch (e: IllegalArgumentException) { actualizar(f.copy(error = e.message, enviado = false)) }
            catch (_: Exception) {
                actualizar(f.copy(enviado = true, error = "No se pudo confirmar. Reintenta el mismo registro; no se duplicará."))
            }
        }
    }
}
