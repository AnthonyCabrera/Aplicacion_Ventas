package com.aplicacionventas.app.ui.venta

import Dinero
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aplicacionventas.app.ui.catalogo.EstadoCatalogo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NuevaVentaDialogo(vm: VentaViewModel, s: EstadoVenta, catalogo: EstadoCatalogo,
    crearCliente: () -> Unit, reintentar: () -> Unit) {
    var buscarCliente by rememberSaveable { mutableStateOf("") }
    var buscarProducto by rememberSaveable { mutableStateOf("") }
    Dialog(onDismissRequest = vm::cerrar, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
        dismissOnClickOutside = false, dismissOnBackPress = !s.guardando)) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing, topBar = {
            TopAppBar(title = { Text("Nueva venta") }, navigationIcon = {
                TextButton(onClick = vm::cerrar, enabled = !s.guardando) { Text("Cerrar") }
            })
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().consumeWindowInsets(padding),
                contentPadding = padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (s.resultado != null) {
                    item {
                        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text("Venta #${s.resultado.id} guardada", style = MaterialTheme.typography.headlineSmall)
                            Text("Total: $${Dinero.centavosATexto(s.resultado.total)} MXN")
                            Text("Pagado: $${Dinero.centavosATexto(s.resultado.pagado)} MXN")
                            Text("Pendiente: $${Dinero.centavosATexto(s.resultado.pendiente)} MXN")
                            Text(if (s.resultado.pendiente == 0L) "Liquidada" else "Con deuda")
                            Button(onClick = { buscarCliente = ""; buscarProducto = ""; vm.otra() }) { Text("Otra venta") }
                            OutlinedButton(onClick = vm::cerrar) { Text("Volver") }
                        }
                    }
                } else {
                    item {
                        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(s.nombre, { v -> vm.cambiar { it.copy(nombre = v) } },
                                label = { Text("Nombre de la venta") }, enabled = !s.guardando,
                                modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Text("Cliente", style = MaterialTheme.typography.titleLarge)
                            val seleccionado = catalogo.clientes.find { it.id == s.clienteId }
                            Text(seleccionado?.let { "${it.nombre} · ID ${it.id} · ${it.telefono.ifEmpty { "Sin teléfono" }}" }
                                ?: "Selecciona un cliente")
                            OutlinedTextField(buscarCliente, { buscarCliente = it }, label = { Text("Buscar cliente") },
                                enabled = !s.guardando, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            TextButton(onClick = crearCliente, enabled = !s.guardando) { Text("Crear cliente") }
                            if (catalogo.cargando) CircularProgressIndicator()
                            catalogo.error?.let {
                                Text(it, color = MaterialTheme.colorScheme.error)
                                TextButton(onClick = reintentar) { Text("Reintentar") }
                            }
                            if (!catalogo.cargando && catalogo.clientes.isEmpty()) Text("Agrega tu primer cliente para continuar.")
                        }
                    }
                    items(catalogo.clientes.filter { it.nombre.contains(buscarCliente.trim(), true) ||
                        it.telefono.contains(buscarCliente.trim()) }, key = { "c${it.id}" }) { c ->
                        TextButton(onClick = { vm.cambiar { it.copy(clienteId = c.id) } },
                            enabled = !s.guardando, modifier = Modifier.padding(horizontal = 24.dp)) {
                            Text("${if (s.clienteId == c.id) "✓ " else ""}${c.nombre} · ID ${c.id} · ${c.telefono.ifEmpty { "Sin teléfono" }}")
                        }
                    }
                    item {
                        OutlinedTextField(buscarProducto, { buscarProducto = it },
                            label = { Text("Buscar producto para agregar") }, enabled = !s.guardando,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp), singleLine = true)
                        if (!catalogo.cargando && catalogo.productos.none { it.activo }) {
                            Text("Agrega productos activos desde el catálogo.", Modifier.padding(24.dp))
                        }
                    }
                    items(catalogo.productos.filter { it.activo && it.nombre.contains(buscarProducto.trim(), true) },
                        key = { "p${it.id}" }) { p ->
                        OutlinedButton(onClick = { vm.agregar(p) }, enabled = !s.guardando,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                            Text("Agregar ${p.nombre} · $${Dinero.centavosATexto(p.precioVentaCentavos)} MXN")
                        }
                    }
                    item { Text("Carrito", Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.titleLarge) }
                    items(s.renglones, key = { "r${it.producto.id}" }) { r ->
                        Card(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(r.producto.nombre)
                                Text("Precio unitario: $${Dinero.centavosATexto(r.producto.precioVentaCentavos)} MXN")
                                val cantidad = s.cantidadesPendientes[r.producto.id] ?: r.cantidad.toString()
                                val valida = cantidad.toIntOrNull()?.let { it > 0 } == true
                                OutlinedTextField(cantidad, { vm.escribirCantidad(r.producto.id, it) }, label = { Text("Cantidad") },
                                    isError = !valida, enabled = !s.guardando, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    supportingText = { Text(if (!valida) "Escribe un entero positivo." else "Pulsa Aplicar para actualizar el subtotal.") })
                                TextButton(onClick = { vm.cantidad(r.producto.id, cantidad) },
                                    enabled = valida && !s.guardando) { Text("Aplicar cantidad") }
                                Text("Cantidad aplicada: ${r.cantidad} · Subtotal: $${Dinero.centavosATexto(r.subtotal)} MXN")
                                TextButton(onClick = { vm.quitar(r.producto.id) }, enabled = !s.guardando) { Text("Quitar") }
                            }
                        }
                    }
                    item {
                        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Total: $${Dinero.centavosATexto(s.totales.total)} MXN", style = MaterialTheme.typography.titleLarge)
                            Text("${if (s.totales.ganancia < 0) "Pérdida bruta" else "Ganancia bruta"}: $${Dinero.centavosATexto(s.totales.ganancia)} MXN")
                            FormaPago.entries.forEach { forma ->
                                Row {
                                    RadioButton(selected = s.forma == forma, onClick = { vm.cambiar { it.copy(forma = forma) } }, enabled = !s.guardando)
                                    TextButton(onClick = { vm.cambiar { it.copy(forma = forma) } }, enabled = !s.guardando) { Text(forma.texto) }
                                }
                            }
                            if (s.forma == FormaPago.PARCIAL) OutlinedTextField(s.importe,
                                { v -> vm.cambiar { it.copy(importe = v) } }, label = { Text("Importe recibido (MXN)") },
                                supportingText = { Text("Punto decimal, máximo dos decimales. Ejemplo: 100.00") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                enabled = !s.guardando, singleLine = true, modifier = Modifier.fillMaxWidth())
                            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            Text("Revisa las cantidades aplicadas y el pago antes de confirmar. La venta guardada no se puede editar.")
                            Button(onClick = vm::guardar, enabled = !s.guardando && !catalogo.cargando && catalogo.error == null,
                                modifier = Modifier.fillMaxWidth()) {
                                Text(if (s.guardando) "Guardando…" else "Confirmar venta")
                            }
                        }
                    }
                }
            }
        }
        if (s.descartar) AlertDialog(onDismissRequest = { vm.cambiar { it.copy(descartar = false) } },
            title = { Text("¿Descartar el carrito?") }, text = { Text("Los cambios aún no se han guardado.") },
            confirmButton = { TextButton(onClick = vm::descartar) { Text("Descartar") } },
            dismissButton = { TextButton(onClick = { vm.cambiar { it.copy(descartar = false) } }) { Text("Seguir editando") } })
    }
}
