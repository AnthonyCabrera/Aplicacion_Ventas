package com.aplicacionventas.app.ui.negocios

import android.content.Context
import androidx.lifecycle.*
import androidx.lifecycle.viewmodel.CreationExtras
import com.aplicacionventas.app.data.*
import com.aplicacionventas.app.data.exportacion.ExportacionRepositorio
import com.aplicacionventas.app.ui.catalogo.CatalogoViewModel
import com.aplicacionventas.app.ui.venta.VentaViewModel
import com.aplicacionventas.app.ui.historial.HistorialViewModel
import com.aplicacionventas.app.ui.deudas.DeudasViewModel
import com.aplicacionventas.app.ui.resumen.ResumenViewModel
import com.aplicacionventas.app.ui.exportacion.ExportacionViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EstadoNegocios(val registro: RegistroNegocios? = null, val ocupado: Boolean = false,
    val error: String? = null, val revision: Int = 0)

@HiltViewModel
class NegociosViewModel @Inject constructor(
    private val repositorio: NegociosRepositorio,
    @param:ApplicationContext private val contexto: Context,
    private val reloj: Clock
) : ViewModel() {
    private val mutable = MutableStateFlow(EstadoNegocios())
    val estado = mutable.asStateFlow()
    init { cargar() }
    fun cargar() = operar { repositorio.cargar() }
    fun cambiar(id: String) = operar { repositorio.cambiar(id) }
    fun crear(nombre: String) = operar { repositorio.crear(nombre) }
    fun renombrar(id: String, nombre: String) = operar { repositorio.renombrar(id, nombre) }

    private fun operar(accion: suspend () -> RegistroNegocios) {
        if (mutable.value.ocupado) return
        mutable.value = mutable.value.copy(ocupado = true, error = null)
        viewModelScope.launch {
            try {
                val registro = accion()
                mutable.value = EstadoNegocios(registro = registro, revision = mutable.value.revision + 1)
            }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                mutable.value = mutable.value.copy(ocupado = false,
                    error = if (e is IllegalArgumentException) e.message ?: "Datos inválidos."
                    else "No se pudo abrir o guardar el negocio. Reintenta.")
            }
        }
    }

    /** Cada clave de ViewModel y cada repositorio quedan ligados a un ID inmutable. */
    fun fabrica(negocio: Negocio): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            val base = repositorio.base(negocio.id)
            val deudas = DeudasRepositorioRoom(base)
            val modelo: ViewModel = when (modelClass) {
                CatalogoViewModel::class.java -> CatalogoViewModel(RepositorioCatalogoRoom(base))
                VentaViewModel::class.java -> VentaViewModel(VentasRepositorioRoom(base))
                HistorialViewModel::class.java -> HistorialViewModel(HistorialRepositorioRoom(base), extras.createSavedStateHandle())
                DeudasViewModel::class.java -> DeudasViewModel(deudas, extras.createSavedStateHandle())
                ResumenViewModel::class.java -> ResumenViewModel(ResumenRepositorioCuentas(deudas), extras.createSavedStateHandle(), reloj)
                ExportacionViewModel::class.java -> ExportacionViewModel(
                    ExportacionRepositorio(base, contexto, reloj, negocio.id) { estado.value.registro
                        ?.negocios?.find { it.id == negocio.id }?.nombre ?: negocio.nombre },
                    extras.createSavedStateHandle())
                else -> error("ViewModel desconocido: ${modelClass.name}")
            }
            return modelo as T
        }
    }
}
