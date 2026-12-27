package com.aplicacionventas.app.ui.exportacion

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun ExportacionTarjeta(
    estado: EstadoExportacion, fecha: LocalDate,
    preparar: () -> Unit, guardar: () -> Unit, descartar: () -> Unit
) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Exportar a Excel", style = MaterialTheme.typography.headlineSmall)
            Text(if (estado.fase == FaseExportacion.INACTIVA) "Negocio actual · Resumen: $fecha" else "Copia del negocio actual")
            Text("Historial completo · Sin restauración", style = MaterialTheme.typography.bodySmall)
            estado.nombre?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
            estado.detalle?.let { Text(it) }
            when (estado.fase) {
                FaseExportacion.INACTIVA ->
                    Button(onClick = preparar, modifier = Modifier.fillMaxWidth()) { Text("Preparar XLSX") }
                FaseExportacion.LISTA -> {
                    Text("Copia preparada. Descarta para actualizar.")
                    Button(onClick = guardar, modifier = Modifier.fillMaxWidth()) { Text("Guardar como…") }
                    TextButton(onClick = descartar) { Text("Descartar") }
                }
                FaseExportacion.PREPARANDO, FaseExportacion.GUARDANDO -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(if (estado.fase == FaseExportacion.PREPARANDO) "Preparando archivo…" else "Guardando copia…")
                }
                FaseExportacion.ELIGIENDO -> Text("Elige el destino.")
            }
            estado.mensaje?.let {
                Text(it, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (estado.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
