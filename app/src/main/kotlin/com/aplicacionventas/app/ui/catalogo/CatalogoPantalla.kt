package com.aplicacionventas.app.ui.catalogo

import Cliente
import Dinero
import Producto
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.aplicacionventas.app.R

@Composable
fun CatalogoPantalla(
    tipo: TipoCatalogo,
    estado: EstadoCatalogo,
    operando: Boolean,
    margenes: PaddingValues,
    crear: () -> Unit,
    editarProducto: (Producto) -> Unit,
    editarCliente: (Cliente) -> Unit,
    cambiarActivo: (Producto) -> Unit,
    reintentar: () -> Unit
) {
    var busqueda by rememberSaveable { mutableStateOf("") }
    var mostrarArchivados by rememberSaveable { mutableStateOf(false) }
    val esProducto = tipo == TipoCatalogo.PRODUCTOS
    val teclado = LocalSoftwareKeyboardController.current
    val consulta = busqueda.trim()
    val productos = estado.productos.filter {
        (it.activo || mostrarArchivados) && it.nombre.contains(consulta, ignoreCase = true)
    }
    val clientes = estado.clientes.filter {
        it.nombre.contains(consulta, ignoreCase = true) || it.telefono.contains(consulta)
    }
    val habilitado = !operando && !estado.cargando && estado.error == null
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxSize().consumeWindowInsets(margenes),
            state = rememberLazyListState(),
            contentPadding = margenes,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(if (esProducto) R.string.productos else R.string.clientes),
                        style = MaterialTheme.typography.headlineLarge)
                    Button(onClick = crear, enabled = habilitado, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(if (esProducto) R.string.nuevo_producto else R.string.nuevo_cliente))
                    }
                    OutlinedTextField(
                        value = busqueda, onValueChange = { busqueda = it },
                        label = { Text(stringResource(if (esProducto) R.string.buscar_producto else R.string.buscar_cliente)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { teclado?.hide() })
                    )
                    if (esProducto) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = mostrarArchivados, onCheckedChange = { mostrarArchivados = it })
                            Text(stringResource(R.string.mostrar_archivados))
                        }
                    }
                }
            }
            when {
                estado.cargando -> item { CircularProgressIndicator(Modifier.padding(24.dp)) }
                estado.error != null -> item {
                    Column(Modifier.padding(horizontal = 24.dp)) {
                        Text(estado.error, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = reintentar) { Text(stringResource(R.string.reintentar)) }
                    }
                }
                (if (esProducto) productos.isEmpty() else clientes.isEmpty()) -> item {
                    Text(stringResource(
                        if (consulta.isNotEmpty()) R.string.sin_coincidencias
                        else if (esProducto) R.string.sin_productos else R.string.sin_clientes
                    ), Modifier.padding(24.dp))
                }
                esProducto -> items(productos, key = { it.id }) { producto ->
                    Card(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(producto.nombre, style = MaterialTheme.typography.titleLarge)
                            if (!producto.activo) Text(stringResource(R.string.archivado), style = MaterialTheme.typography.labelLarge)
                            Text(stringResource(R.string.precio_valor, Dinero.centavosATexto(producto.precioVentaCentavos)))
                            Text(stringResource(R.string.costo_valor, Dinero.centavosATexto(producto.costoCompraCentavos)))
                            GananciaTexto(Dinero.restarCentavos(producto.precioVentaCentavos, producto.costoCompraCentavos))
                            // Acciones en columna para que sigan legibles con fuentes grandes.
                            TextButton(onClick = { editarProducto(producto) }, enabled = habilitado) {
                                Text(stringResource(R.string.editar))
                            }
                            TextButton(onClick = { cambiarActivo(producto) }, enabled = habilitado) {
                                Text(stringResource(if (producto.activo) R.string.archivar else R.string.reactivar))
                            }
                        }
                    }
                }
                else -> items(clientes, key = { it.id }) { cliente ->
                    Card(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(cliente.nombre, style = MaterialTheme.typography.titleLarge)
                            Text(if (cliente.telefono.isEmpty()) stringResource(R.string.sin_telefono) else cliente.telefono)
                            TextButton(onClick = { editarCliente(cliente) }, enabled = habilitado) {
                                Text(stringResource(R.string.editar))
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
internal fun GananciaTexto(centavos: Long) {
    Text(
        stringResource(if (centavos < 0) R.string.perdida_valor else R.string.ganancia_valor,
            Dinero.centavosATexto(centavos)),
        color = if (centavos < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    )
}
