package com.aplicacionventas.app.ui.resumen

import Dinero
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter

fun LazyListScope.resumenDiario(
    estado: EstadoResumen, textoFecha: String, errorFecha: String?,
    escribirFecha: (String) -> Unit, aplicarFecha: () -> Unit, hoy: () -> Unit,
    reintentar: () -> Unit, nuevaVenta: () -> Unit, deudas: () -> Unit
) {
    item(key = "fechaResumen") {
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Resumen diario", style = MaterialTheme.typography.headlineSmall)
            Text("Mostrando ${if (estado.sigueHoy) "hoy: " else ""}${estado.fecha.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}")
            Text(estado.zona.id, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(textoFecha, escribirFecha, label = { Text("Fecha (AAAA-MM-DD)") },
                supportingText = { Text(errorFecha ?: "AAAA-MM-DD") },
                isError = errorFecha != null, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = aplicarFecha, modifier = Modifier.fillMaxWidth()) { Text("Consultar") }
            OutlinedButton(onClick = hoy, modifier = Modifier.fillMaxWidth()) { Text("Hoy") }
            Button(onClick = nuevaVenta, modifier = Modifier.fillMaxWidth()) { Text("Nueva venta") }
            OutlinedButton(onClick = deudas, modifier = Modifier.fillMaxWidth()) { Text("Ver deudas") }
        }
    }
    when {
        estado.cargando -> item(key = "cargandoResumen") {
            CircularProgressIndicator(Modifier.padding(horizontal = 24.dp))
        }
        estado.error != null -> item(key = "errorResumen") {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Text(estado.error, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = reintentar) { Text("Reintentar resumen") }
            }
        }
        estado.datos != null -> {
            val r = estado.datos
            item(key = "ventasResumen") {
                Indicador("Total vendido", r.vendido, "${r.numeroVentas} ventas")
            }
            item(key = "gananciaResumen") {
                Indicador(if (r.gananciaBruta < 0) "Pérdida bruta" else "Ganancia bruta", r.gananciaBruta,
                    "Sin gastos")
            }
            item(key = "cobradoResumen") {
                Indicador("Cobrado", r.cobrado,
                    "Pagos: ${moneda(r.pagosEnDinero)} · " +
                        "Excedentes: ${moneda(r.excedentesRecibidos)}")
            }
            item(key = "creditoResumen") {
                Indicador("Crédito usado", r.creditoAplicado,
                    "No suma a cobros")
            }
            item(key = "pendienteResumen") {
                Indicador("Pendiente del día", r.pendienteActualVentasDelDia,
                    "Saldo actual de esas ventas")
            }
            item(key = "deudaResumen") {
                Indicador("Deuda actual", r.deudaTotalActual,
                    "Todas las fechas")
            }
            item(key = "notaResumen") {
                Text("Fechas según la zona del dispositivo.",
                    Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun moneda(valor: Long) = "$" + Dinero.centavosATexto(valor) + " MXN"

@Composable
private fun Indicador(titulo: String, importe: Long, explicacion: String) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            Text(moneda(importe), style = MaterialTheme.typography.headlineSmall)
            Text(explicacion, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
