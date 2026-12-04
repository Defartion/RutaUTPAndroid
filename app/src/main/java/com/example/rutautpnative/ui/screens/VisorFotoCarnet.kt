package com.example.rutautpnative.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.rutautpnative.data.CarnetPerfil
import com.example.rutautpnative.data.imagenes.CarnetImageStore
import com.example.rutautpnative.ui.components.AppHaptics
import com.example.rutautpnative.ui.components.EditorEncuadre
import com.example.rutautpnative.ui.components.recordarFocoDeTitulo
import com.example.rutautpnative.ui.components.rememberFuentesFoto
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*

//----Foto del carné (CarnetScannerView de iOS)----
// La foto guardada (o una invitación a añadirla), «Tomar foto», «Elegir de la
// galería» y «Ajustar encuadre». Tocar la foto la abre ampliable.
@Composable
fun VisorFotoCarnet(empresa: TematicaEmpresa, onCerrar: () -> Unit) {
    val contexto = LocalContext.current
    val foto by produceState<Bitmap?>(null, empresa.id, CarnetImageStore.revision) { value = CarnetImageStore.cargar(contexto, empresa.id) }
    var encuadrar by remember { mutableStateOf<Bitmap?>(null) }
    var guardando by remember { mutableStateOf(false) }
    var errorGuardado by remember { mutableStateOf(false) }
    var permisoDenegado by remember { mutableStateOf(false) }
    var verFoto by remember { mutableStateOf(false) }
    val fuentes = rememberFuentesFoto(onPermisoDenegado = { permisoDenegado = true }) { if (it != null) encuadrar = it }
    val titulo = CarnetPerfil.FOTO.titulo(empresa)
    Dialog(onDismissRequest = { if (!guardando) onCerrar() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = AppSurface) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Text(titulo, style = HeadlineXs, color = OnSurface, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 88.dp).semantics { heading() }.then(recordarFocoDeTitulo(titulo)))
                    TextButton(onClick = onCerrar, enabled = !guardando, modifier = Modifier.align(Alignment.CenterEnd)) {
                        Text(L.t("Listo", "Done"), style = BodyMdMedium, color = AcentoInterfaz)
                    }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    val imagen = foto
                    if (imagen != null) {
                        Image(imagen.asImageBitmap(), null, contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                                .clickable(role = Role.Button) { verFoto = true }
                                .semantics { contentDescription = L.t("Ver la foto del carné completa", "View the whole card photo") })
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.CheckCircle, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
                            Text(L.t("Foto guardada en este dispositivo", "Photo saved on this device"), style = BodySm, color = AcentoInterfaz)
                        }
                    } else Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SurfaceContainerLow)
                        .padding(vertical = 40.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Icon(Icons.Outlined.Badge, null, tint = AcentoInterfaz, modifier = Modifier.size(64.dp))
                        Text(L.t("Tu carné, siempre a mano", "Your card, always handy"), style = HeadlineSm, color = OnSurface, textAlign = TextAlign.Center)
                        Text(L.t("Añade una foto donde se vea completo y el texto sea legible.", "Add a photo showing the entire card with readable text."),
                            style = BodySm, color = OnSurfaceVariant, textAlign = TextAlign.Center)
                    }
                    if (guardando) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(L.t("Guardando foto…", "Saving photo…"), style = BodySm, color = OnSurfaceVariant)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = { fuentes.camara() }, enabled = !guardando, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryFill, contentColor = OnPrimaryFill)) {
                            Icon(Icons.Filled.PhotoCamera, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(L.t("Tomar foto", "Take photo"))
                        }
                        OutlinedButton(onClick = { fuentes.galeria() }, enabled = !guardando, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.PhotoLibrary, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                            Text(L.t("Elegir de la galería", "Choose from photo library"), color = AcentoInterfaz)
                        }
                        if (imagen != null) OutlinedButton(onClick = { encuadrar = imagen }, enabled = !guardando, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.Crop, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                            Text(L.t("Ajustar encuadre", "Adjust framing"), color = AcentoInterfaz)
                        }
                    }
                    Text(if (empresa == TematicaEmpresa.UTP)
                            L.t("Puedes cambiar la foto cuando quieras. Se conserva al cerrar la app. Guardarla no verifica tu identidad universitaria.",
                                "You can replace the photo anytime. It stays saved after closing the app. Saving it does not verify your university identity.")
                        else L.f("Puedes cambiar la foto cuando quieras. Se conserva al cerrar la app y pertenece a tu carnet de {0}. Guardarla no verifica tu identidad ni tu vínculo laboral.",
                            "You can replace the photo anytime. It stays saved after closing the app and belongs to your {0} card. Saving it does not verify your identity or employment.", empresa.nombre),
                        style = BodyXs, color = OnSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }
    }
    if (verFoto) foto?.let { imagen -> VisorAmpliable(imagen) { verFoto = false } }
    encuadrar?.let { bitmap ->
        EditorEncuadre(bitmap, circular = false, onGuardar = { recorte ->
            encuadrar = null; guardando = true
            val ok = CarnetImageStore.guardar(contexto, empresa.id, recorte)
            guardando = false
            if (ok) AppHaptics.exito() else errorGuardado = true
        }, onCancelar = { encuadrar = null })
    }
    if (errorGuardado) AlertDialog(onDismissRequest = { errorGuardado = false },
        title = { Text(L.t("No se pudo guardar la foto", "Couldn't save photo")) },
        text = { Text(L.t("La foto anterior se conserva. Comprueba el espacio disponible e inténtalo de nuevo.", "Your previous photo is preserved. Check available storage and try again.")) },
        confirmButton = { TextButton(onClick = { errorGuardado = false }) { Text(L.t("Aceptar", "OK")) } })
    if (permisoDenegado) AlertDialog(onDismissRequest = { permisoDenegado = false },
        title = { Text(L.t("Permiso de cámara", "Camera permission")) },
        text = { Text(L.t("Activa el acceso a la cámara o elige una foto de la galería.", "Enable camera access or choose a photo from your library.")) },
        confirmButton = { TextButton(onClick = {
            permisoDenegado = false
            runCatching { contexto.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.fromParts("package", contexto.packageName, null))) }
        }) { Text(L.t("Abrir Ajustes", "Open Settings")) } },
        dismissButton = { TextButton(onClick = { permisoDenegado = false }) { Text(L.t("Cancelar", "Cancel")) } })
}

/** Foto del carné ampliable (VisorFotoCarnet de iOS): entera al abrir, pellizco y doble toque. */
@Composable
private fun VisorAmpliable(imagen: Bitmap, onCerrar: () -> Unit) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var desplazamiento by remember { mutableStateOf(Offset.Zero) }
    val transformacion = rememberTransformableState { cambio, pan, _ ->
        zoom = (zoom * cambio).coerceIn(1f, 6f)
        desplazamiento = if (zoom == 1f) Offset.Zero else desplazamiento + pan
    }
    fun reiniciar() { zoom = 1f; desplazamiento = Offset.Zero }
    Dialog(onDismissRequest = onCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = AppSurface) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                    Text(L.t("Foto del carné", "Card photo"), style = HeadlineXs, color = OnSurface, modifier = Modifier.semantics { heading() })
                    TextButton(onClick = onCerrar, modifier = Modifier.align(Alignment.CenterEnd)) {
                        Text(L.t("Cerrar", "Close"), style = BodyMdMedium, color = AcentoInterfaz)
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp)) {
                    Image(imagen.asImageBitmap(), null, contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                            .graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = desplazamiento.x; translationY = desplazamiento.y }
                            .transformable(transformacion)
                            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { if (zoom > 1.01f) reiniciar() else zoom = 2.5f }) }
                            .semantics {
                                contentDescription = L.t("Foto del carné", "Card photo")
                                stateDescription = L.f("Ampliación {0} por ciento", "Zoom {0} percent", (zoom * 100).toInt().toString())
                                customActions = listOf(
                                    CustomAccessibilityAction(L.t("Acercar", "Zoom in")) { zoom = (zoom + 0.5f).coerceAtMost(6f); true },
                                    CustomAccessibilityAction(L.t("Alejar", "Zoom out")) { zoom = (zoom - 0.5f).coerceAtLeast(1f); if (zoom == 1f) desplazamiento = Offset.Zero; true },
                                    CustomAccessibilityAction(L.t("Ver foto completa", "Fit whole photo")) { reiniciar(); true },
                                    CustomAccessibilityAction(L.t("Mover foto arriba", "Move photo up")) { desplazamiento += Offset(0f, -60f); true },
                                    CustomAccessibilityAction(L.t("Mover foto abajo", "Move photo down")) { desplazamiento += Offset(0f, 60f); true },
                                    CustomAccessibilityAction(L.t("Mover foto a la izquierda", "Move photo left")) { desplazamiento += Offset(-60f, 0f); true },
                                    CustomAccessibilityAction(L.t("Mover foto a la derecha", "Move photo right")) { desplazamiento += Offset(60f, 0f); true }
                                )
                            })
                    // Solo ampliado: salida rápida a la vista completa.
                    if (zoom > 1.01f) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp).clip(CircleShape)
                        .background(SurfaceContainerHigh.copy(alpha = .92f))
                        .clickable(role = Role.Button, onClickLabel = L.t("Vuelve a mostrar el carné entero en pantalla", "Shows the whole card on screen again")) { reiniciar() }
                        .padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.FitScreen, null, tint = OnSurface, modifier = Modifier.size(16.dp))
                        Text(L.t("Ver completo", "Fit whole card"), style = BodyXsMedium, color = OnSurface)
                    }
                }
            }
        }
    }
}
