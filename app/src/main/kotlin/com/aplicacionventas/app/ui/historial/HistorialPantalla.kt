package com.aplicacionventas.app.ui.historial

import Dinero
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalLayoutDirection
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun dinero(valor: Long) = "$" + Dinero.centavosATexto(valor) + " MXN"
private fun fecha(valor: Long): String = Instant.ofEpochMilli(valor).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))

@Composable
fun HistorialPantalla(s: EstadoHistorial, margenes: PaddingValues, vm: HistorialViewModel) {
    val direccion = LocalLayoutDirection.current
    var elegirCliente by rememberSaveable { mutableStateOf(false) }
    var buscarCliente by rememberSaveable { mutableStateOf("") }
    val clientes = s.ventas.map { it.registro.venta }.distinctBy { it.clienteId }
        .sortedWith(compareBy({ it.clienteNombre.lowercase() }, { it.clienteId }))
    val cliente = clientes.find { it.clienteId == s.filtros.clienteId }
    LazyColumn(Modifier.fillMaxSize().consumeWindowInsets(margenes),
        contentPadding = PaddingValues(
            top = margenes.calculateTopPadding() + 16.dp,
            bottom = margenes.calculateBottomPadding() + 100.dp,
            start = margenes.calculateStartPadding(direccion) + 24.dp,
            end = margenes.calculateEndPadding(direccion) + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Historial de ventas", style = MaterialTheme.typography.headlineSmall)
            Text("Más recientes primero · Fechas en ${ZoneId.systemDefault().id}")
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(s.filtros.desde, { vm.filtrar(s.filtros.copy(desde = it)) },
                    label = { Text("Desde (AAAA-MM-DD)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                OutlinedTextField(s.filtros.hasta, { vm.filtrar(s.filtros.copy(hasta = it)) },
                    label = { Text("Hasta (AAAA-MM-DD)") }, singleLine = true,
                    supportingText = { Text("Opcionales; se incluyen ambos días completos.") },
                    modifier = Modifier.fillMaxWidth())
                s.errorFiltro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Text(cliente?.let { "Cliente: ${it.clienteNombre} · ID ${it.clienteId}" }
                    ?: s.filtros.clienteId?.let { "Cliente ID $it" } ?: "Todos los clientes")
                TextButton(onClick = { elegirCliente = !elegirCliente }) {
                    Text(if (elegirCliente) "Cerrar selección" else "Filtrar por cliente")
                }
                if (elegirCliente) {
                    OutlinedTextField(buscarCliente, { buscarCliente = it },
                        label = { Text("Buscar nombre histórico o ID") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    TextButton(onClick = {
                        vm.filtrar(s.filtros.copy(clienteId = null)); elegirCliente = false
                    }) { Text("Todos los clientes") }
                    Text("Se muestran clientes con ventas. El nombre corresponde a su venta más reciente.")
                }
            }
        }
        if (elegirCliente) {
            val coincidencias = clientes.filter {
                it.clienteNombre.contains(buscarCliente.trim(), true) ||
                    it.clienteId.toString() == buscarCliente.trim()
            }
            if (coincidencias.isEmpty()) item { Text("No hay clientes que coincidan.") }
            items(coincidencias, key = { "cliente${it.clienteId}" }) { c ->
                OutlinedButton(onClick = {
                    vm.filtrar(s.filtros.copy(clienteId = c.clienteId)); elegirCliente = false
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("${c.clienteNombre} · ID ${c.clienteId}")
                }
            }
        }
        item {
            Column {
                Text("Estado de pago", style = MaterialTheme.typography.titleMedium)
                EstadoPago.entries.forEach { pago ->
                    FilterChip(selected = s.filtros.pago == pago,
                        onClick = { vm.filtrar(s.filtros.copy(pago = pago)) }, label = { Text(pago.texto) })
                }
                TextButton(onClick = {
                    vm.filtrar(FiltrosHistorial()); elegirCliente = false; buscarCliente = ""
                }) { Text("Limpiar filtros") }
            }
        }
        when {
            s.cargando -> item { CircularProgressIndicator() }
            s.error != null -> item {
                Text(s.error, color = MaterialTheme.colorScheme.error)
                Button(onClick = vm::reintentar) { Text("Reintentar") }
            }
            s.errorFiltro != null -> item { Text("Corrige las fechas para consultar las ventas.") }
            s.ventas.isEmpty() -> item { Text("Todavía no hay ventas. Registra la primera con Nueva venta.") }
            s.visibles.isEmpty() -> item { Text("No hay ventas con estos filtros.") }
            else -> {
                item { Text("${s.visibles.size} ventas") }
                items(s.visibles, key = { "venta${it.registro.venta.id}" }) { v ->
                    Card(onClick = { vm.abrir(v.registro.venta.id) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("#${v.registro.venta.id} · ${v.registro.venta.nombre}",
                                style = MaterialTheme.typography.titleMedium)
                            Text("${v.registro.venta.clienteNombre} · ID ${v.registro.venta.clienteId}")
                            Text(fecha(v.registro.venta.fechaEpochMillis))
                            Text("Total: ${dinero(v.total)}")
                            Text("Pagado: ${dinero(v.pagado)} · Pendiente: ${dinero(v.pendiente)}")
                            Text(if (v.liquidada) "Liquidada" else "Con deuda")
                            Text("Ver detalle", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalleVentaDialogo(id: Long, s: EstadoHistorial, cerrar: () -> Unit, reintentar: () -> Unit,
    abonar: (Long) -> Unit) {
    val direccion = LocalLayoutDirection.current
    val v = s.ventas.find { it.registro.venta.id == id }
    Dialog(onDismissRequest = cerrar, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
        dismissOnClickOutside = false)) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing, topBar = {
            TopAppBar(title = { Text("Venta #$id") }, navigationIcon = {
                TextButton(onClick = cerrar) { Text("Cerrar") }
            })
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().consumeWindowInsets(padding),
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding() + 16.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp,
                    start = padding.calculateStartPadding(direccion) + 24.dp,
                    end = padding.calculateEndPadding(direccion) + 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    s.cargando -> item { CircularProgressIndicator() }
                    s.error != null -> item {
                        Text(s.error, color = MaterialTheme.colorScheme.error)
                        Button(onClick = reintentar) { Text("Reintentar") }
                    }
                    v == null -> item { Text("No se encontró esta venta.") }
                    else -> {
                        item {
                            Text(v.registro.venta.nombre, style = MaterialTheme.typography.headlineSmall)
                            Text("Cliente: ${v.registro.venta.clienteNombre} · ID ${v.registro.venta.clienteId}")
                            Text("Fecha: ${fecha(v.registro.venta.fechaEpochMillis)}")
                            Text("Zona horaria: ${ZoneId.systemDefault().id}")
                            Text("Los productos confirmados no se editan. Nombres y precios corresponden al momento de la venta.")
                        }
                        item { Text("Productos", style = MaterialTheme.typography.titleLarge) }
                        items(v.registro.detalles.sortedBy { it.id }, key = { "detalle${it.id}" }) { d ->
                            val subtotal = Dinero.multiplicarCentavos(d.precioCentavos, d.cantidad)
                            val costo = Dinero.multiplicarCentavos(d.costoCentavos, d.cantidad)
                            OutlinedCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(d.nombre, style = MaterialTheme.typography.titleMedium)
                                    Text("Cantidad: ${d.cantidad}")
                                    Text("Precio unitario: ${dinero(d.precioCentavos)}")
                                    Text("Costo unitario: ${dinero(d.costoCentavos)}")
                                    Text("Subtotal: ${dinero(subtotal)}")
                                    Text("Ganancia/pérdida bruta: ${dinero(Dinero.restarCentavos(subtotal, costo))}")
                                }
                            }
                        }
                        item {
                            Text("Total: ${dinero(v.total)}", style = MaterialTheme.typography.titleLarge)
                            Text("Costo total: ${dinero(v.costo)}")
                            Text("${if (v.ganancia < 0) "Pérdida bruta" else "Ganancia bruta"}: ${dinero(v.ganancia)}")
                            Text("La ganancia bruta no equivale al dinero cobrado.")
                            Text("Pagado: ${dinero(v.pagado)}")
                            Text("Pendiente: ${dinero(v.pendiente)}")
                            Text(if (v.liquidada) "Liquidada" else "Con deuda")
                        }
                        if (!v.liquidada) item {
                            Button(onClick = { abonar(id) }) { Text("Registrar abono") }
                        }
                        item { Text("Pagos y crédito aplicado", style = MaterialTheme.typography.titleLarge) }
                        if (v.registro.pagos.isEmpty()) item {
                            Text(if (v.total == 0L) "Total cero: no requiere pago." else "Sin pagos registrados.")
                        }
                        items(v.registro.pagos.sortedWith(compareBy({ it.fechaEpochMillis }, { it.id })),
                            key = { "pago${it.id}" }) { pago ->
                            Text("${fecha(pago.fechaEpochMillis)} · ${dinero(pago.importeCentavos)}")
                            Text(if (pago.origen == "SALDO_A_FAVOR") "Saldo a favor aplicado (sin cobro nuevo)" else "Dinero recibido")
                        }
                    }
                }
            }
        }
    }
}
