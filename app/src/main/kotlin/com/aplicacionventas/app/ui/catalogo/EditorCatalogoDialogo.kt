package com.aplicacionventas.app.ui.catalogo

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aplicacionventas.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorCatalogoDialogo(editor: EstadoEditor, modelo: CatalogoViewModel) {
    val esProducto = editor.tipo == TipoCatalogo.PRODUCTOS
    Dialog(
        onDismissRequest = modelo::solicitarCerrar,
        properties = DialogProperties(
            usePlatformDefaultWidth = false, decorFitsSystemWindows = false,
            dismissOnClickOutside = false, dismissOnBackPress = !editor.guardando
        )
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(
                        if (esProducto) {
                            if (editor.id == 0L) R.string.nuevo_producto else R.string.editar_producto
                        } else {
                            if (editor.id == 0L) R.string.nuevo_cliente else R.string.editar_cliente
                        }
                    )) },
                    navigationIcon = {
                        TextButton(onClick = modelo::solicitarCerrar, enabled = !editor.guardando) {
                            Text(stringResource(R.string.cancelar))
                        }
                    }
                )
            }
        ) { margenes ->
            Box(Modifier.fillMaxSize().padding(margenes).consumeWindowInsets(margenes),
                contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.widthIn(max = 640.dp).fillMaxWidth()
                        .verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CampoEditor(
                        editor.datos.nombre, modelo::cambiarNombre, R.string.nombre,
                        editor.errorNombre, !editor.guardando, KeyboardType.Text
                    )
                    if (esProducto) {
                        Text(stringResource(R.string.regla_importes), style = MaterialTheme.typography.bodyMedium)
                        CampoEditor(
                            editor.datos.costo, modelo::cambiarCosto, R.string.costo,
                            editor.errorCosto, !editor.guardando, KeyboardType.Decimal
                        )
                        CampoEditor(
                            editor.datos.precio, modelo::cambiarPrecio, R.string.precio,
                            editor.errorPrecio, !editor.guardando, KeyboardType.Decimal
                        )
                        editor.gananciaCentavos?.let { GananciaTexto(it) }
                    } else {
                        CampoEditor(
                            editor.datos.telefono, modelo::cambiarTelefono, R.string.telefono,
                            null, !editor.guardando, KeyboardType.Phone
                        )
                    }
                    editor.errorGeneral?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Button(onClick = modelo::guardar, enabled = !editor.guardando,
                        modifier = Modifier.fillMaxWidth()) {
                        if (editor.guardando) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(12.dp))
                        }
                        Text(stringResource(if (editor.guardando) R.string.guardando else R.string.guardar))
                    }
                }
            }
        }
        if (editor.confirmarDescarte) {
            AlertDialog(
                onDismissRequest = modelo::seguirEditando,
                title = { Text(stringResource(R.string.descartar_titulo)) },
                text = { Text(stringResource(R.string.descartar_descripcion)) },
                confirmButton = { TextButton(onClick = modelo::descartar) {
                    Text(stringResource(R.string.descartar))
                } },
                dismissButton = { TextButton(onClick = modelo::seguirEditando) {
                    Text(stringResource(R.string.seguir_editando))
                } }
            )
        }
    }
}

@Composable
private fun CampoEditor(
    valor: String, cambiar: (String) -> Unit, etiqueta: Int,
    error: String?, habilitado: Boolean, teclado: KeyboardType
) {
    OutlinedTextField(
        value = valor, onValueChange = cambiar, enabled = habilitado,
        label = { Text(stringResource(etiqueta)) },
        isError = error != null,
        supportingText = if (error != null) { { Text(error) } } else null,
        singleLine = true, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = teclado, imeAction = ImeAction.Next)
    )
}
