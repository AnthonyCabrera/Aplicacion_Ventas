package com.aplicacionventas.app.ui.deudas

import Dinero
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aplicacionventas.app.data.OrigenAbono
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun dinero(v: Long) = "$" + Dinero.centavosATexto(v) + " MXN"
private fun fecha(v: Long) = Instant.ofEpochMilli(v).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))

@Composable
fun DeudasPantalla(s: EstadoDeudas, margenes: PaddingValues, vm: DeudasViewModel, verVenta: (Long) -> Unit) {
    var buscar by rememberSaveable { mutableStateOf("") }
    var todas by rememberSaveable { mutableStateOf(false) }
    var movimientosCliente by rememberSaveable { mutableStateOf<Long?>(null) }
    val direccion = LocalLayoutDirection.current
    val cuentas = s.cuentas.filter {
        (todas || it.deuda > 0 || it.credito > 0) &&
            (it.cliente.nombre.contains(buscar.trim(), true) || it.cliente.telefono.contains(buscar.trim()) ||
                it.cliente.id.toString() == buscar.trim())
    }
    LazyColumn(Modifier.fillMaxSize().consumeWindowInsets(margenes),
        contentPadding = PaddingValues(
            start = margenes.calculateStartPadding(direccion) + 24.dp,
            end = margenes.calculateEndPadding(direccion) + 24.dp,
            top = margenes.calculateTopPadding() + 16.dp, bottom = margenes.calculateBottomPadding() + 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Deudas y saldo a favor", style = MaterialTheme.typography.headlineSmall)
            Text("Elige la venta a la que aplicarás el abono. El crédito no se reparte automáticamente.")
        }
        item {
            OutlinedTextField(buscar, { buscar = it }, label = { Text("Buscar cliente, teléfono o ID") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            FilterChip(selected = todas, onClick = { todas = !todas },
                label = { Text("Mostrar también cuentas liquidadas") })
        }
        when {
            s.cargando -> item { CircularProgressIndicator() }
            s.error != null -> item {
                Text(s.error, color = MaterialTheme.colorScheme.error)
                Button(onClick = vm::reintentarLectura) { Text("Reintentar") }
            }
            cuentas.isEmpty() -> item { Text("No hay cuentas que coincidan con estos filtros.") }
            else -> cuentas.forEach { cuenta ->
                item(key = "cliente${cuenta.cliente.id}") {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${cuenta.cliente.nombre} · ID ${cuenta.cliente.id}",
                                style = MaterialTheme.typography.titleLarge)
                            Text(cuenta.cliente.telefono.ifBlank { "Sin teléfono" })
                            Text("Deuda actual: ${dinero(cuenta.deuda)}")
                            Text("Saldo a favor disponible: ${dinero(cuenta.credito)}")
                            if (cuenta.credito > 0) Text("Puedes usar este crédito en una venta pendiente de este cliente.")
                            if (cuenta.movimientos.isNotEmpty()) TextButton(onClick = {
                                movimientosCliente = if (movimientosCliente == cuenta.cliente.id) null else cuenta.cliente.id
                            }) { Text(if (movimientosCliente == cuenta.cliente.id) "Ocultar movimientos" else "Ver abonos y crédito") }
                        }
                    }
                }
                items(cuenta.ventas.filter { it.pendiente > 0 }, key = { "venta${it.registro.venta.id}" }) { v ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Venta #${v.registro.venta.id} · ${v.registro.venta.nombre}")
                            Text(fecha(v.registro.venta.fechaEpochMillis))
                            Text("Pendiente: ${dinero(v.pendiente)}")
                            Button(onClick = { vm.abrir(v.registro.venta.id) }) { Text("Registrar abono") }
                            TextButton(onClick = { verVenta(v.registro.venta.id) }) { Text("Ver detalle") }
                        }
                    }
                }
                if (movimientosCliente == cuenta.cliente.id) {
                    items(cuenta.movimientos, key = { "movimiento${it.id}" }) { m ->
                        Column(Modifier.padding(8.dp)) {
                            Text("Venta #${m.ventaId} · ${fecha(m.fechaEpochMillis)}")
                            Text(if (m.origen == OrigenAbono.EFECTIVO.name)
                                "Dinero recibido: ${dinero(m.importeCentavos)}"
                                else "Saldo a favor utilizado: ${dinero(m.importeCentavos)}")
                            Text("Aplicado a la venta: ${dinero(m.aplicadoCentavos)}")
                            if (m.variacionCreditoCentavos > 0) Text("Excedente a favor: ${dinero(m.variacionCreditoCentavos)}")
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AbonoDialogo(s: FormularioAbono, cuentas: EstadoDeudas, vm: DeudasViewModel) {
    val cuenta = cuentas.cuentas.find { c -> c.ventas.any { it.registro.venta.id == s.ventaId } }
    val venta = cuenta?.ventas?.find { it.registro.venta.id == s.ventaId }
    val direccion = LocalLayoutDirection.current
    Dialog(onDismissRequest = vm::cerrar, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
        dismissOnClickOutside = false, dismissOnBackPress = !s.guardando)) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing, topBar = {
            TopAppBar(title = { Text("Abono a venta #${s.ventaId}") }, navigationIcon = {
                TextButton(onClick = vm::cerrar, enabled = !s.guardando) { Text("Cerrar") }
            })
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().consumeWindowInsets(padding),
                contentPadding = PaddingValues(
                    start = padding.calculateStartPadding(direccion) + 24.dp,
                    end = padding.calculateEndPadding(direccion) + 24.dp,
                    top = padding.calculateTopPadding() + 16.dp, bottom = padding.calculateBottomPadding() + 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (s.resultado != null) {
                    item {
                        val r = s.resultado
                        Text("Abono confirmado", style = MaterialTheme.typography.headlineSmall)
                        Text("Venta #${r.ventaId} · Aplicado: ${dinero(r.aplicado)}")
                        Text("Pendiente al registrar: ${dinero(r.pendiente)}")
                        Text("Saldo a favor disponible al registrar: ${dinero(r.creditoDisponible)}")
                        if (r.variacionCredito > 0) Text("Excedente guardado: ${dinero(r.variacionCredito)}")
                        if (r.variacionCredito < 0) Text("Se utilizó crédito existente; no se recibió dinero nuevo.")
                        Button(onClick = vm::cerrar) { Text("Volver") }
                    }
                } else {
                    item {
                        if (cuentas.cargando) CircularProgressIndicator()
                        cuentas.error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = vm::reintentarLectura) { Text("Reintentar lectura") }
                        }
                        if (venta != null) {
                            Text(venta.registro.venta.nombre, style = MaterialTheme.typography.headlineSmall)
                            Text("Cliente: ${cuenta.cliente.nombre} · ID ${cuenta.cliente.id}")
                            Text("Pendiente actual: ${dinero(venta.pendiente)}")
                            Text("Saldo a favor disponible: ${dinero(cuenta.credito)}")
                        } else if (!cuentas.cargando && cuentas.error == null) Text("No se encontró la venta.")
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OrigenAbono.entries.forEach { origen ->
                                FilterChip(selected = s.origen == origen,
                                    onClick = { vm.editar(origen = origen) }, enabled = s.editable,
                                    label = { Text(origen.texto) })
                            }
                            OutlinedTextField(s.importe, { vm.editar(importe = it) },
                                label = { Text(if (s.origen == OrigenAbono.EFECTIVO) "Dinero recibido (MXN)" else "Crédito a aplicar (MXN)") },
                                supportingText = { Text("Punto decimal y hasta dos decimales. Ejemplo: 50.00") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                enabled = s.editable, singleLine = true, modifier = Modifier.fillMaxWidth())
                            if (s.origen == OrigenAbono.EFECTIVO) {
                                Row {
                                    Checkbox(s.excedente, { vm.editar(excedente = it) }, enabled = s.editable)
                                    Text("Guardar lo que exceda la deuda de esta venta como saldo a favor del mismo cliente.",
                                        Modifier.weight(1f).padding(top = 8.dp))
                                }
                            } else Text("Usar saldo a favor reduce el pendiente, sin registrar dinero nuevo recibido.")
                            val importe = runCatching { Dinero.textoACentavos(s.importe) }.getOrNull()
                            if (importe != null && importe > 0 && venta != null) {
                                val aplicado = minOf(importe, venta.pendiente)
                                if (s.origen == OrigenAbono.EFECTIVO && (importe <= venta.pendiente || s.excedente)) {
                                    Text("Se aplicarán ${dinero(aplicado)} a esta venta.")
                                    Text("Excedente a favor: ${dinero(Dinero.restarCentavos(importe, aplicado))}")
                                }
                            }
                            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            if (s.intentoEnviado && !s.guardando) Text("Reintenta para recuperar o confirmar este mismo abono.")
                            Button(onClick = vm::guardar,
                                enabled = !s.guardando && (s.intentoEnviado ||
                                    (!cuentas.cargando && cuentas.error == null && venta != null && venta.pendiente > 0)),
                                modifier = Modifier.fillMaxWidth()) {
                                Text(if (s.guardando) "Guardando…" else if (s.intentoEnviado) "Reintentar confirmación" else "Confirmar abono")
                            }
                        }
                    }
                }
            }
        }
        if (s.descartar) AlertDialog(onDismissRequest = vm::seguirEditando,
            title = { Text("¿Descartar el abono?") },
            text = { Text("El importe escrito todavía no se ha confirmado.") },
            confirmButton = { TextButton(onClick = vm::descartar) { Text("Descartar") } },
            dismissButton = { TextButton(onClick = vm::seguirEditando) { Text("Seguir editando") } })
    }
}
