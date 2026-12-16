package com.aplicacionventas.app.ui.catalogo

import Cliente
import Dinero
import Producto
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aplicacionventas.app.data.CatalogoRepositorio
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TipoCatalogo { PRODUCTOS, CLIENTES }

data class EstadoCatalogo(
    val cargando: Boolean = true,
    val productos: List<Producto> = emptyList(),
    val clientes: List<Cliente> = emptyList(),
    val error: String? = null
)

data class DatosEditor(
    val nombre: String = "",
    val telefono: String = "",
    val costo: String = "",
    val precio: String = ""
)

data class EstadoEditor(
    val abierto: Boolean = false,
    val tipo: TipoCatalogo = TipoCatalogo.PRODUCTOS,
    val id: Long = 0L,
    val datos: DatosEditor = DatosEditor(),
    val originales: DatosEditor = DatosEditor(),
    val guardando: Boolean = false,
    val confirmarDescarte: Boolean = false,
    val errorNombre: String? = null,
    val errorCosto: String? = null,
    val errorPrecio: String? = null,
    val errorGeneral: String? = null
) {
    val tieneCambios: Boolean get() = datos != originales

    val gananciaCentavos: Long?
        get() = try {
            Dinero.restarCentavos(Dinero.textoACentavos(datos.precio), Dinero.textoACentavos(datos.costo))
        } catch (_: IllegalArgumentException) {
            null
        }
}

/** Los registros viven en Room; aquí solo se conserva el estado de pantalla y del borrador. */
@HiltViewModel
class CatalogoViewModel @Inject constructor(private val repositorio: CatalogoRepositorio) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoCatalogo())
    val estado = _estado.asStateFlow()
    private val _editor = MutableStateFlow(EstadoEditor())
    val editor = _editor.asStateFlow()
    private val _operando = MutableStateFlow(false)
    val operando = _operando.asStateFlow()
    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje = _mensaje.asStateFlow()
    private var observacion: Job? = null

    init { recargar() }

    fun recargar() {
        observacion?.cancel()
        _estado.update { it.copy(cargando = true, error = null) }
        observacion = viewModelScope.launch {
            combine(repositorio.observarProductos(), repositorio.observarClientes()) { productos, clientes ->
                EstadoCatalogo(cargando = false, productos = productos, clientes = clientes)
            }.catch { error ->
                if (error is CancellationException) throw error
                _estado.update { it.copy(cargando = false, error = "No se pudo abrir el catálogo. Intenta de nuevo.") }
            }.collect { _estado.value = it }
        }
    }

    fun abrirProducto(producto: Producto? = null) {
        if (_operando.value || _editor.value.abierto) return
        val datos = producto?.let {
            DatosEditor(
                nombre = it.nombre,
                costo = Dinero.centavosATexto(it.costoCompraCentavos),
                precio = Dinero.centavosATexto(it.precioVentaCentavos)
            )
        } ?: DatosEditor()
        _editor.value = EstadoEditor(
            abierto = true, tipo = TipoCatalogo.PRODUCTOS,
            id = producto?.id ?: 0L, datos = datos, originales = datos
        )
    }

    fun abrirCliente(cliente: Cliente? = null) {
        if (_operando.value || _editor.value.abierto) return
        val datos = cliente?.let { DatosEditor(nombre = it.nombre, telefono = it.telefono) } ?: DatosEditor()
        _editor.value = EstadoEditor(
            abierto = true, tipo = TipoCatalogo.CLIENTES,
            id = cliente?.id ?: 0L, datos = datos, originales = datos
        )
    }

    fun cambiarNombre(texto: String) = cambiar {
        it.copy(datos = it.datos.copy(nombre = texto), errorNombre = null, errorGeneral = null)
    }
    fun cambiarTelefono(texto: String) = cambiar {
        it.copy(datos = it.datos.copy(telefono = texto), errorGeneral = null)
    }
    fun cambiarCosto(texto: String) = cambiar {
        it.copy(datos = it.datos.copy(costo = texto), errorCosto = null, errorGeneral = null)
    }
    fun cambiarPrecio(texto: String) = cambiar {
        it.copy(datos = it.datos.copy(precio = texto), errorPrecio = null, errorGeneral = null)
    }

    private fun cambiar(transformar: (EstadoEditor) -> EstadoEditor) {
        if (!_operando.value && _editor.value.abierto) _editor.update(transformar)
    }

    fun solicitarCerrar() {
        if (_operando.value) return
        if (_editor.value.tieneCambios) _editor.update { it.copy(confirmarDescarte = true) }
        else _editor.value = EstadoEditor()
    }

    fun seguirEditando() { _editor.update { it.copy(confirmarDescarte = false) } }

    fun descartar() {
        if (!_operando.value) _editor.value = EstadoEditor()
    }

    fun guardar() {
        val actual = _editor.value
        if (_operando.value || !actual.abierto) return
        val errorNombre = if (actual.datos.nombre.isBlank()) "El nombre no puede estar vacío." else null
        val esProducto = actual.tipo == TipoCatalogo.PRODUCTOS
        val costo = if (esProducto) importe(actual.datos.costo) else Result.success(0L)
        val precio = if (esProducto) importe(actual.datos.precio) else Result.success(0L)
        _editor.update {
            it.copy(
                errorNombre = errorNombre,
                errorCosto = costo.exceptionOrNull()?.message,
                errorPrecio = precio.exceptionOrNull()?.message,
                errorGeneral = null
            )
        }
        if (errorNombre != null || costo.isFailure || precio.isFailure) return

        // Se marca antes de lanzar la corrutina para bloquear dos pulsaciones seguidas.
        _operando.value = true
        _editor.update { it.copy(guardando = true, confirmarDescarte = false) }
        viewModelScope.launch {
            try {
                if (esProducto) {
                    repositorio.guardarProducto(
                        actual.id, actual.datos.nombre, costo.getOrThrow(), precio.getOrThrow()
                    )
                } else {
                    repositorio.guardarCliente(actual.id, actual.datos.nombre, actual.datos.telefono)
                }
                _editor.value = EstadoEditor()
                _mensaje.value = if (esProducto) "Producto guardado." else "Cliente guardado."
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalArgumentException) {
                _editor.update { it.copy(errorGeneral = error.message ?: "Los datos no son válidos.") }
            } catch (_: Exception) {
                _editor.update { it.copy(errorGeneral = "No se pudo guardar. Conservamos el formulario para que lo intentes de nuevo.") }
            } finally {
                _operando.value = false
                _editor.update { it.copy(guardando = false) }
            }
        }
    }

    fun cambiarActivo(producto: Producto) {
        if (_operando.value || _editor.value.abierto) return
        _operando.value = true
        viewModelScope.launch {
            try {
                repositorio.cambiarActivo(producto.id, !producto.activo)
                _mensaje.value = if (producto.activo) "Producto archivado." else "Producto reactivado."
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _mensaje.value = "No se pudo cambiar el estado del producto. Intenta de nuevo."
            } finally {
                _operando.value = false
            }
        }
    }

    fun consumirMensaje(mensaje: String) {
        if (_mensaje.value == mensaje) _mensaje.value = null
    }

    private fun importe(texto: String): Result<Long> = try {
        Result.success(Dinero.textoACentavos(texto))
    } catch (error: IllegalArgumentException) {
        Result.failure(error)
    }
}
