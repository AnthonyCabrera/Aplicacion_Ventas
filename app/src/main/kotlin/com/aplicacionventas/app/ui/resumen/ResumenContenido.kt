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
            Text("Zona horaria: ${estado.zona.id}")
            OutlinedTextField(textoFecha, escribirFecha, label = { Text("Consultar fecha (AAAA-MM-DD)") },
                supportingText = { Text(errorFecha ?: "Escribe una fecha y pulsa Consultar, o vuelve a Hoy.") },
                isError = errorFecha != null, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = aplicarFecha, modifier = Modifier.fillMaxWidth()) { Text("Consultar fecha") }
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
                Indicador("Total vendido", r.vendido, "${r.numeroVentas} ventas realizadas en la fecha seleccionada.")
            }
            item(key = "gananciaResumen") {
                Indicador(if (r.gananciaBruta < 0) "Pérdida bruta" else "Ganancia bruta", r.gananciaBruta,
                    "Precio menos costo de los productos vendidos ese día. No descuenta gastos ni equivale a dinero cobrado.")
            }
            item(key = "cobradoResumen") {
                Indicador("Dinero cobrado ese día", r.cobrado,
                    "Incluye abonos de ventas de otras fechas. Pagos en dinero: ${moneda(r.pagosEnDinero)}. " +
                        "Excedentes recibidos como saldo a favor: ${moneda(r.excedentesRecibidos)}.")
            }
            item(key = "creditoResumen") {
                Indicador("Saldo a favor utilizado ese día", r.creditoAplicado,
                    "Crédito aplicado a ventas. No es dinero nuevo recibido y no se suma a los cobros.")
            }
            item(key = "pendienteResumen") {
                Indicador("Pendiente actual de las ventas de ese día", r.pendienteActualVentasDelDia,
                    "Considera todos los pagos registrados hasta ahora, incluso posteriores. No es el saldo al cierre de aquel día.")
            }
            item(key = "deudaResumen") {
                Indicador("Deuda total actual", r.deudaTotalActual,
                    "Pendiente de todas las ventas, de cualquier fecha. No descuenta crédito que aún no se ha aplicado.")
            }
            item(key = "notaResumen") {
                Text("Cambiar la zona horaria del dispositivo puede reagrupar registros cercanos a medianoche.",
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
