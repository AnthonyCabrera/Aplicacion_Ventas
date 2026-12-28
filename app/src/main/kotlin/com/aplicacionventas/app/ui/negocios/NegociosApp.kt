package com.aplicacionventas.app.ui.negocios

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aplicacionventas.app.data.Negocio
import com.aplicacionventas.app.ui.VentasApp

@Composable
fun NegociosApp(modelo: NegociosViewModel = hiltViewModel()) {
    var personal by rememberSaveable { mutableStateOf(false) }
    if (personal) {
        com.aplicacionventas.app.ui.personal.FinanzasPantalla(salir = { personal = false })
        return
    }
    val estado by modelo.estado.collectAsStateWithLifecycle()
    val registro = estado.registro
    if (registro == null) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
            if (estado.ocupado) CircularProgressIndicator()
            estado.error?.let { Text(it); Button(onClick = modelo::cargar) { Text("Reintentar") } }
        }
        return
    }
    val negocio = registro.negocios.first { it.id == registro.activo }
    key(negocio.id) {
        val fabrica = remember(negocio.id) { modelo.fabrica(negocio) }
        VentasApp(negocio.id, fabrica) { habilitado ->
            SelectorNegocio(negocio, estado, habilitado, modelo, { personal = true })
        }
    }
}

@Composable
private fun SelectorNegocio(actual: Negocio, estado: EstadoNegocios, habilitado: Boolean, modelo: NegociosViewModel,
    abrirPersonal: () -> Unit) {
    var abierto by rememberSaveable { mutableStateOf(false) }
    var edicion by rememberSaveable { mutableStateOf("") }
    var nombre by rememberSaveable { mutableStateOf("") }
    var revisionVista by rememberSaveable { mutableIntStateOf(estado.revision) }
    // La rotación no descarta el nombre en edición; solo cierra tras guardar con éxito.
    LaunchedEffect(estado.revision) {
        if (revisionVista != estado.revision) {
            abierto = false; edicion = ""; revisionVista = estado.revision
        }
    }
    Surface {
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp)) {
            TextButton(onClick = { abierto = true }, enabled = habilitado && !estado.ocupado) {
                Text(actual.nombre + " ▾", style = MaterialTheme.typography.titleLarge,
                    maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            TextButton(onClick = abrirPersonal, enabled = habilitado && !estado.ocupado) { Text("Finanzas personales") }
            if (!habilitado) Text("Finaliza el formulario o la exportación.", style = MaterialTheme.typography.bodySmall)
            if (estado.ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
            estado.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
    if (abierto) AlertDialog(
        onDismissRequest = { if (!estado.ocupado) { abierto = false; edicion = "" } },
        title = { Text(when (edicion) { "nuevo" -> "Nuevo negocio"; "nombre" -> "Nombre del negocio"; else -> "Negocios" }) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (edicion.isEmpty()) {
                    estado.registro?.negocios?.forEach { negocio ->
                        TextButton(onClick = { modelo.cambiar(negocio.id) }, enabled = !estado.ocupado,
                            modifier = Modifier.fillMaxWidth()) {
                            Text(negocio.nombre + if (negocio.id == actual.id) " •" else "")
                        }
                    }
                    OutlinedButton(onClick = { nombre = ""; edicion = "nuevo" }, enabled = !estado.ocupado) { Text("Nuevo negocio") }
                    TextButton(onClick = { nombre = actual.nombre; edicion = "nombre" }, enabled = !estado.ocupado) { Text("Renombrar") }
                } else {
                    OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre") },
                        singleLine = true, enabled = !estado.ocupado, modifier = Modifier.fillMaxWidth())
                }
                estado.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (edicion.isNotEmpty()) TextButton(onClick = {
                if (edicion == "nuevo") modelo.crear(nombre) else modelo.renombrar(actual.id, nombre)
            }, enabled = !estado.ocupado && nombre.isNotBlank()) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = { abierto = false; edicion = "" }, enabled = !estado.ocupado) { Text("Cerrar") } }
    )
}
