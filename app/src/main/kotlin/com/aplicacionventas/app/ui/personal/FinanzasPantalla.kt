package com.aplicacionventas.app.ui.personal

import Dinero
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.*
import com.aplicacionventas.app.data.personal.*
import java.time.LocalDate

private fun dinero(valor: Long) = "$" + Dinero.centavosATexto(valor)

@Composable
fun FinanzasPantalla(salir: () -> Unit, modelo: FinanzasViewModel = hiltViewModel()) {
    val estado by modelo.estado.collectAsStateWithLifecycle()
    val form by modelo.formulario.collectAsStateWithLifecycle()
    var apartado by rememberSaveable { mutableStateOf("Resumen") }
    val dispatcher = rememberNavigationEventDispatcherOwner(enabled = form.accion.isEmpty())
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides dispatcher) {
        NavigationBackHandler(state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
            isBackEnabled = form.accion.isEmpty(), onBackCompleted = salir)
    }
    Scaffold(
        topBar = {
            Surface {
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp)) {
                    TextButton(onClick = salir, enabled = form.accion.isEmpty()) { Text("‹ Negocios") }
                    Text("Finanzas personales", style = MaterialTheme.typography.headlineSmall,
                        fontStyle = FontStyle.Italic, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("Resumen", "Cuentas", "Registro").forEach { titulo ->
                            TextButton(onClick = { apartado = titulo }) {
                                Text(titulo, fontFamily = FontFamily.Serif,
                                    fontWeight = if (apartado == titulo) FontWeight.Bold else FontWeight.Normal,
                                    fontStyle = if (apartado == titulo) FontStyle.Italic else FontStyle.Normal)
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
            contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                estado.error != null -> item {
                    Text(estado.error!!, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = modelo::reintentar) { Text("Reintentar") }
                }
                estado.datos == null -> item { CircularProgressIndicator() }
                else -> {
                    val datos = estado.datos!!
                    when (apartado) {
                        "Resumen" -> {
                            item {
                                Text("Acumulado · MXN", style = MaterialTheme.typography.labelLarge)
                                Cifra("Saldo disponible registrado", datos.disponible)
                                Cifra("Deuda pendiente", datos.deuda)
                                Cifra("Disponible menos deuda", datos.balance)
                                Cifra("Ingresos", datos.ingresos)
                                Cifra("Ingresos pasivos (incluidos)", datos.pasivos)
                                Cifra("Gastos", datos.gastos)
                                Cifra("Pagos de deuda", datos.pagos)
                                Cifra("Capital invertido", datos.invertido)
                                Text("Capital aportado menos retiros; no es valor de mercado.", style = MaterialTheme.typography.bodySmall)
                                if (datos.disponible < 0) Text("Las salidas superan el dinero registrado.", color = MaterialTheme.colorScheme.error)
                            }
                            item {
                                Button(onClick = { modelo.movimiento(TipoMovimiento.INGRESO) }, modifier = Modifier.fillMaxWidth()) { Text("Ingreso") }
                                OutlinedButton(onClick = { modelo.movimiento(TipoMovimiento.PASIVO) }, modifier = Modifier.fillMaxWidth()) { Text("Ingreso pasivo") }
                                OutlinedButton(onClick = { modelo.movimiento(TipoMovimiento.GASTO) }, modifier = Modifier.fillMaxWidth()) { Text("Gasto · efectivo o crédito") }
                                if (datos.movimientos.none { it.tipo == TipoMovimiento.INICIAL.name })
                                    TextButton(onClick = { modelo.movimiento(TipoMovimiento.INICIAL) }) { Text("Saldo inicial disponible") }
                            }
                            item { Text("Próximos pagos", style = MaterialTheme.typography.titleLarge) }
                            val pendientes = datos.cuentas.filter { it.cuenta.tipo != TipoCuenta.INVERSION.name && it.saldo > 0 && it.cuenta.fechaPago.isNotEmpty() }.sortedBy { it.cuenta.fechaPago }
                            if (pendientes.isEmpty()) item { Text("Sin pagos pendientes con fecha") }
                            items(pendientes, key = { "pago-" + it.cuenta.id }) { c -> TarjetaCuenta(c, modelo) }
                        }
                        "Cuentas" -> {
                            item {
                                TipoCuenta.entries.forEach { tipo ->
                                    OutlinedButton(onClick = { modelo.nuevaCuenta(tipo) }, modifier = Modifier.fillMaxWidth()) { Text("+ ${tipo.texto}") }
                                }
                            }
                            if (datos.cuentas.isEmpty()) item { Text("Sin cuentas") }
                            items(datos.cuentas, key = { it.cuenta.id }) { TarjetaCuenta(it, modelo) }
                        }
                        else -> {
                            if (datos.movimientos.isEmpty()) item { Text("Sin movimientos") }
                            items(datos.movimientos, key = { it.id }) { m ->
                                Card(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text(m.concepto, style = MaterialTheme.typography.titleMedium)
                                        Text("${TipoMovimiento.valueOf(m.tipo).texto} · ${dinero(m.importe)}")
                                        Text(m.fecha)
                                        m.cuentaId?.let { id -> Text(datos.cuentas.first { it.cuenta.id == id }.cuenta.nombre) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (form.accion.isNotEmpty()) FormularioFinanzas(form, estado.datos, modelo)
}

@Composable
private fun Cifra(titulo: String, valor: Long) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(titulo, style = MaterialTheme.typography.labelLarge)
        Text(dinero(valor), style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun TarjetaCuenta(s: SaldoPersonal, modelo: FinanzasViewModel) {
    val c = s.cuenta
    val inversion = c.tipo == TipoCuenta.INVERSION.name
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(c.nombre, style = MaterialTheme.typography.titleLarge)
            Text(TipoCuenta.valueOf(c.tipo).texto)
            Text((if (inversion) "Capital: " else "Deuda: ") + dinero(s.saldo), style = MaterialTheme.typography.titleMedium)
            if (!inversion && c.fechaPago.isNotEmpty()) {
                val vencida = s.saldo > 0 && LocalDate.parse(c.fechaPago).isBefore(LocalDate.now())
                Text("Pago: ${c.fechaPago}" + if (vencida) " · Vencido" else "",
                    color = if (vencida) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
            if (inversion) {
                TextButton(onClick = { modelo.movimiento(TipoMovimiento.APORTE, c.id) }) { Text("Aportar") }
                TextButton(onClick = { modelo.movimiento(TipoMovimiento.RETIRO, c.id) }, enabled = s.saldo > 0) { Text("Retirar capital") }
                TextButton(onClick = { modelo.movimiento(TipoMovimiento.PASIVO, c.id) }) { Text("Registrar rendimiento") }
            } else {
                TextButton(onClick = { modelo.movimiento(TipoMovimiento.PAGO, c.id) }, enabled = s.saldo > 0) { Text("Pagar deuda") }
                TextButton(onClick = { modelo.movimiento(TipoMovimiento.CARGO, c.id) }) { Text("Gasto a crédito") }
                TextButton(onClick = { modelo.fecha(c) }) { Text("Fecha de pago") }
            }
        }
    }
}

@Composable
private fun FormularioFinanzas(f: FormularioPersonal, datos: ResumenPersonal?, modelo: FinanzasViewModel) {
    val editable = !f.guardando && !f.enviado
    AlertDialog(
        onDismissRequest = modelo::cerrar,
        title = { Text(when (f.accion) {
            "cuenta" -> "Nueva ${TipoCuenta.valueOf(f.tipo).texto.lowercase()}"
            "fecha" -> "Fecha de pago"
            else -> TipoMovimiento.valueOf(f.tipo).texto
        }) },
        text = {
            Column(Modifier.imePadding().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (f.accion != "fecha") {
                    OutlinedTextField(f.nombre, { modelo.editar { s -> s.copy(nombre = it) } },
                        label = { Text(if (f.accion == "cuenta") "Nombre" else "Concepto") }, singleLine = true, enabled = editable)
                }
                if (f.accion == "movimiento" && f.tipo in listOf(TipoMovimiento.GASTO.name, TipoMovimiento.CARGO.name)) {
                    Row {
                        FilterChip(selected = f.tipo == TipoMovimiento.GASTO.name,
                            onClick = { modelo.editar { it.copy(tipo = TipoMovimiento.GASTO.name, cuenta = null) } },
                            enabled = editable, label = { Text("Efectivo") })
                        Spacer(Modifier.width(8.dp))
                        FilterChip(selected = f.tipo == TipoMovimiento.CARGO.name,
                            onClick = { modelo.editar { it.copy(tipo = TipoMovimiento.CARGO.name, cuenta = null) } },
                            enabled = editable, label = { Text("Crédito") })
                    }
                }
                val necesitaCuenta = f.accion == "movimiento" && f.tipo in listOf("CARGO", "PAGO", "APORTE", "RETIRO")
                if (necesitaCuenta || (f.accion == "movimiento" && f.tipo == "PASIVO")) {
                    val inversiones = f.tipo in listOf("APORTE", "RETIRO", "PASIVO")
                    val opciones = datos?.cuentas.orEmpty().filter { (it.cuenta.tipo == "INVERSION") == inversiones }
                    var abierto by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { abierto = true }, enabled = editable) {
                            Text(opciones.find { it.cuenta.id == f.cuenta }?.cuenta?.nombre ?: "Seleccionar cuenta")
                        }
                        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
                            if (!necesitaCuenta) DropdownMenuItem(text = { Text("Sin inversión asociada") },
                                onClick = { modelo.editar { it.copy(cuenta = null) }; abierto = false })
                            opciones.forEach { c ->
                                DropdownMenuItem(text = { Text(c.cuenta.nombre + " · " + dinero(c.saldo)) },
                                    onClick = { modelo.editar { it.copy(cuenta = c.cuenta.id) }; abierto = false })
                            }
                        }
                    }
                    if (opciones.isEmpty() && necesitaCuenta) Text("Primero agrega una cuenta en Cuentas.")
                }
                if (f.accion != "fecha" && !(f.accion == "cuenta" && f.tipo == "INVERSION")) {
                    OutlinedTextField(f.importe, { modelo.editar { s -> s.copy(importe = it) } },
                        label = { Text(if (f.accion == "cuenta") "Deuda previa (MXN)" else "Importe (MXN)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, enabled = editable)
                }
                if (!(f.accion == "cuenta" && f.tipo == "INVERSION")) {
                    OutlinedTextField(f.fecha, { modelo.editar { s -> s.copy(fecha = it) } },
                        label = { Text(if (f.accion == "movimiento") "Fecha (AAAA-MM-DD)" else "Pago (AAAA-MM-DD)") },
                        singleLine = true, enabled = editable)
                }
                if (f.accion == "cuenta" && f.tipo != "INVERSION") Text("Deuda existente; no registra ingreso ni gasto.")
                if (f.tipo == "PAGO") Text("Sale del saldo disponible y reduce la deuda.")
                if (f.tipo == "PASIVO") Text("Registra solo dinero recibido.")
                f.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = modelo::guardar, enabled = !f.guardando) {
            Text(if (f.guardando) "Guardando…" else if (f.enviado) "Reintentar" else "Guardar")
        } },
        dismissButton = { TextButton(onClick = modelo::cerrar, enabled = !f.guardando) { Text("Cerrar") } }
    )
    if (f.descartar) AlertDialog(onDismissRequest = modelo::continuar,
        title = { Text("¿Descartar cambios?") },
        confirmButton = { TextButton(onClick = modelo::descartar) { Text("Descartar") } },
        dismissButton = { TextButton(onClick = modelo::continuar) { Text("Continuar") } })
}
