package com.aplicacionventas.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.aplicacionventas.app.R
import com.aplicacionventas.app.ui.catalogo.EstadoCatalogo

@Composable
fun InicioPantalla(
    margenes: PaddingValues,
    estado: EstadoCatalogo,
    verProductos: () -> Unit,
    verClientes: () -> Unit,
    reintentar: () -> Unit,
    resumen: LazyListScope.() -> Unit = {},
    exportacion: @Composable () -> Unit = {}
) {
    var mostrarInformacion by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().consumeWindowInsets(margenes),
            contentPadding = margenes,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.inicio_titulo), style = MaterialTheme.typography.displaySmall,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    HorizontalDivider(Modifier.width(48.dp), color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            resumen()
            item { exportacion() }
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Icon(painterResource(R.drawable.ic_venta), null, Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.catalogos_titulo), style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        when {
                            estado.cargando -> CircularProgressIndicator()
                            estado.error != null -> {
                                Text(estado.error, color = MaterialTheme.colorScheme.error)
                                TextButton(onClick = reintentar) { Text(stringResource(R.string.reintentar)) }
                            }
                            else -> Text(stringResource(R.string.catalogos_conteo,
                                estado.productos.count { it.activo }, estado.clientes.size))
                        }
                        Button(onClick = verProductos, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.productos))
                        }
                        OutlinedButton(onClick = verClientes, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.clientes))
                        }
                    }
                }
            }
            item {
                TextButton(onClick = { mostrarInformacion = true }, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(stringResource(R.string.acerca_accion))
                }
            }
            item { Spacer(Modifier.height(96.dp)) }
        }
    }
    if (mostrarInformacion) {
        AlertDialog(
            onDismissRequest = { mostrarInformacion = false },
            title = { Text(stringResource(R.string.acerca_titulo)) },
            text = { Text(stringResource(R.string.acerca_descripcion)) },
            confirmButton = { TextButton(onClick = { mostrarInformacion = false }) {
                Text(stringResource(R.string.cerrar))
            } }
        )
    }
}

@Preview(name = "Inicio claro", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun InicioClaroPreview() {
    TemaVentas(oscuro = false) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing) {
            InicioPantalla(it, EstadoCatalogo(cargando = false), {}, {}, {})
        }
    }
}

@Preview(name = "Inicio oscuro", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun InicioOscuroPreview() {
    TemaVentas(oscuro = true) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing) {
            InicioPantalla(it, EstadoCatalogo(cargando = false), {}, {}, {})
        }
    }
}
