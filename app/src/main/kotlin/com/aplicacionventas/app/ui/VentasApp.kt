package com.aplicacionventas.app.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.aplicacionventas.app.data.exportacion.MIME_XLSX
import com.aplicacionventas.app.ui.exportacion.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aplicacionventas.app.ui.venta.*
import com.aplicacionventas.app.ui.historial.*
import com.aplicacionventas.app.ui.deudas.*
import com.aplicacionventas.app.ui.resumen.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aplicacionventas.app.R
import com.aplicacionventas.app.ui.catalogo.*

private enum class Seccion(val texto: Int, val icono: Int) {
    INICIO(R.string.inicio, R.drawable.ic_venta),
    PRODUCTOS(R.string.productos, R.drawable.ic_producto),
    CLIENTES(R.string.clientes, R.drawable.ic_cliente),
    HISTORIAL(R.string.historial, R.drawable.ic_venta),
    DEUDAS(R.string.deudas, R.drawable.ic_deuda)
}

@Composable
fun VentasApp(negocioId: String, fabrica: ViewModelProvider.Factory, selector: @Composable (Boolean) -> Unit) {
    val modelo: CatalogoViewModel = viewModel(key = "$negocioId:catalogo", factory = fabrica)
    val venta: VentaViewModel = viewModel(key = "$negocioId:venta", factory = fabrica)
    val estadoVenta by venta.estado.collectAsStateWithLifecycle()
    val historial: HistorialViewModel = viewModel(key = "$negocioId:historial", factory = fabrica)
    val estadoHistorial by historial.estado.collectAsStateWithLifecycle()
    val ventaSeleccionada by historial.seleccionada.collectAsStateWithLifecycle()
    val deudas: DeudasViewModel = viewModel(key = "$negocioId:deudas", factory = fabrica)
    val estadoDeudas by deudas.estado.collectAsStateWithLifecycle()
    val abono by deudas.formulario.collectAsStateWithLifecycle()
    val exportacion: ExportacionViewModel = viewModel(key = "$negocioId:exportacion", factory = fabrica)
    val estadoExportacion by exportacion.estado.collectAsStateWithLifecycle()
    val guardarXlsx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(MIME_XLSX),
        onResult = exportacion::recibirDestino)
    val resumen: ResumenViewModel = viewModel(key = "$negocioId:resumen", factory = fabrica)
    val estadoResumen by resumen.estado.collectAsStateWithLifecycle()
    val fechaResumen by resumen.textoFecha.collectAsStateWithLifecycle()
    val errorFechaResumen by resumen.errorFecha.collectAsStateWithLifecycle()
    val ciclo = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(ciclo, resumen) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) resumen.actualizarTiempo()
        }
        ciclo.addObserver(observador)
        onDispose { ciclo.removeObserver(observador) }
    }
    val estado by modelo.estado.collectAsStateWithLifecycle()
    val editor by modelo.editor.collectAsStateWithLifecycle()
    val operando by modelo.operando.collectAsStateWithLifecycle()
    val mensaje by modelo.mensaje.collectAsStateWithLifecycle()
    var seccionNombre by rememberSaveable { mutableStateOf(Seccion.INICIO.name) }
    val seccion = Seccion.valueOf(seccionNombre)
    val estadosPantallas = rememberSaveableStateHolder()
    val avisos = remember { SnackbarHostState() }
    LaunchedEffect(mensaje) {
        mensaje?.let { avisos.showSnackbar(it); modelo.consumirMensaje(it) }
    }
    val despachador = rememberNavigationEventDispatcherOwner(
        enabled = seccion != Seccion.INICIO && !editor.abierto && !estadoVenta.abierto && ventaSeleccionada == null && !abono.abierto
    )
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides despachador) {
        NavigationBackHandler(
            state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
            isBackEnabled = seccion != Seccion.INICIO && !editor.abierto && !estadoVenta.abierto && ventaSeleccionada == null && !abono.abierto,
            onBackCompleted = { seccionNombre = Seccion.INICIO.name }
        )
    }
    val tecladoVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Box(Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(avisos) },
            topBar = { selector(!editor.abierto && !operando && !estadoVenta.abierto && !estadoVenta.guardando &&
                !abono.abierto && !abono.guardando && !(abono.intentoEnviado && abono.resultado == null) &&
                ventaSeleccionada == null && estadoExportacion.fase == FaseExportacion.INACTIVA) },
            floatingActionButton = { ExtendedFloatingActionButton(onClick = venta::abrir) { Text("Nueva venta") } },
            bottomBar = {
                if (!tecladoVisible) NavigationBar {
                    Seccion.entries.forEach { destino ->
                        NavigationBarItem(
                            selected = seccion == destino,
                            onClick = { seccionNombre = destino.name },
                            icon = { Icon(painterResource(destino.icono), contentDescription = null) },
                            label = { Text(stringResource(destino.texto),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Serif),
                                fontWeight = if (seccion == destino) FontWeight.Bold else FontWeight.Normal,
                                fontStyle = if (seccion == destino) FontStyle.Italic else FontStyle.Normal) }
                        )
                    }
                }
            }
        ) { margenes ->
            estadosPantallas.SaveableStateProvider(seccion.name) {
                when (seccion) {
                    Seccion.INICIO -> InicioPantalla(
                        margenes, estado,
                        { seccionNombre = Seccion.PRODUCTOS.name },
                        { seccionNombre = Seccion.CLIENTES.name },
                        modelo::recargar,
                        resumen = {
                            resumenDiario(estadoResumen, fechaResumen, errorFechaResumen,
                                resumen::escribirFecha, resumen::aplicarFecha, resumen::hoy, resumen::reintentar,
                                venta::abrir, { seccionNombre = Seccion.DEUDAS.name })
                        },
                        exportacion = {
                            ExportacionTarjeta(estadoExportacion, estadoResumen.fecha,
                                preparar = { exportacion.preparar(estadoResumen.fecha, estadoResumen.zona) },
                                guardar = {
                                    exportacion.elegirDestino()?.let { nombre ->
                                        try { guardarXlsx.launch(nombre) }
                                        catch (_: ActivityNotFoundException) { exportacion.falloSelector() }
                                        catch (_: SecurityException) { exportacion.falloSelector() }
                                    }
                                },
                                descartar = exportacion::descartar)
                        }
                    )
                    Seccion.HISTORIAL -> HistorialPantalla(estadoHistorial, margenes, historial)
                    Seccion.DEUDAS -> DeudasPantalla(estadoDeudas, margenes, deudas, historial::abrir)
                    else -> CatalogoPantalla(
                        tipo = if (seccion == Seccion.PRODUCTOS) TipoCatalogo.PRODUCTOS else TipoCatalogo.CLIENTES,
                        estado = estado, operando = operando, margenes = margenes,
                        crear = {
                            if (seccion == Seccion.PRODUCTOS) modelo.abrirProducto() else modelo.abrirCliente()
                        },
                        editarProducto = modelo::abrirProducto,
                        editarCliente = modelo::abrirCliente,
                        cambiarActivo = modelo::cambiarActivo,
                        reintentar = modelo::recargar
                    )
                }
            }
        }
        Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)))
    }
    ventaSeleccionada?.let { DetalleVentaDialogo(it, estadoHistorial, historial::cerrar, historial::reintentar, deudas::abrir) }
    if (estadoVenta.abierto) NuevaVentaDialogo(venta, estadoVenta, estado,
        crearCliente = { modelo.abrirCliente() }, reintentar = modelo::recargar)
    if (editor.abierto) EditorCatalogoDialogo(editor, modelo)
    if (abono.abierto) AbonoDialogo(abono, estadoDeudas, deudas)
}
