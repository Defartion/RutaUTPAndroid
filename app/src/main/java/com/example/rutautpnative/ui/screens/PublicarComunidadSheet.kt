package com.example.rutautpnative.ui.screens

import android.graphics.Bitmap
import android.location.Geocoder
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.model.TipoReporte
import com.example.rutautpnative.ui.components.OpcionFoto
import com.example.rutautpnative.ui.components.rememberSelectorFoto
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

//----Formulario de publicar en la comunidad----
// Demo (igual que en iOS): NO inserta el reporte en el feed. Publicar solo
// muestra la confirmación y cierra. Sin foto ni ubicación (pasos aparte).

private const val MAX_CARACTERES = 200

//----Textos contextuales según el tipo elegido (traducidos, cada variante suya)----
private fun detallePara(tipo: TipoReporte) = when (tipo) {
    TipoReporte.ALERTA     -> L.t("Cuenta qué pasó: robo, acoso, persona sospechosa o accidente. Indica el lugar aproximado.", "Tell us what happened: robbery, harassment, suspicious person or accident. Indicate the approximate place.")
    TipoReporte.TRAFICO    -> L.t("Reporta congestión, choques o desvíos que estén afectando tu ruta ahora mismo.", "Report congestion, crashes or detours affecting your route right now.")
    TipoReporte.SUGERENCIA -> L.t("Propón mejoras: frecuencias, limpieza, nuevos paraderos o precios justos.", "Suggest improvements: frequency, cleanliness, new stops or fair prices.")
    TipoReporte.OTRO       -> L.t("Cualquier otra cosa que la comunidad deba saber.", "Anything else the community should know.")
}

private fun placeholderPara(tipo: TipoReporte) = when (tipo) {
    TipoReporte.ALERTA     -> L.t("Ej. Vi a una persona sospechosa cerca del paradero…", "E.g. I saw a suspicious person by the bus stop…")
    TipoReporte.TRAFICO    -> L.t("Ej. Choque en Av. España, tráfico detenido…", "E.g. Crash on Av. España, traffic stopped…")
    TipoReporte.SUGERENCIA -> L.t("Ej. La línea B debería pasar más seguido…", "E.g. Route B should run more often…")
    TipoReporte.OTRO       -> L.t("¿Qué sucede?", "What happened?")
}

private fun chipsPara(tipo: TipoReporte): List<String> = when (tipo) {
    TipoReporte.ALERTA     -> listOf(L.t("Robo en el paradero", "Robbery at the bus stop"), L.t("Persona sospechosa", "Suspicious person"), L.t("Accidente", "Accident"))
    TipoReporte.TRAFICO    -> listOf(L.t("Tráfico detenido", "Traffic stopped"), L.t("Choque", "Crash"), L.t("Desvío en la ruta", "Detour on the route"))
    TipoReporte.SUGERENCIA -> listOf(L.t("Más frecuencia", "More frequency"), L.t("Nuevo paradero", "New bus stop"), L.t("Mejor limpieza", "Better cleaning"))
    TipoReporte.OTRO       -> emptyList()
}

private fun iconoPara(tipo: TipoReporte): ImageVector = when (tipo) {
    TipoReporte.ALERTA     -> Icons.Filled.Warning
    TipoReporte.TRAFICO    -> Icons.Filled.DirectionsCar
    TipoReporte.SUGERENCIA -> Icons.Filled.Lightbulb
    TipoReporte.OTRO       -> Icons.Filled.ChatBubbleOutline
}

//----Geocodificación inversa con Geocoder nativo----
// (Gratis, sin API key. Si no hay dirección disponible, devuelve la coordenada cruda.)
@Suppress("DEPRECATION")
private suspend fun geocodificar(context: android.content.Context, punto: LatLng): String =
    withContext(Dispatchers.IO) {
        try {
            Geocoder(context, Locale("es", "PE"))
                .getFromLocation(punto.latitude, punto.longitude, 1)
                ?.firstOrNull()
                ?.getAddressLine(0)
        } catch (e: Exception) {
            null
        } ?: "%.4f, %.4f".format(punto.latitude, punto.longitude)
    }

//----Tarjeta de tipo de reporte (selector de 4)----
@Composable
private fun TipoCard(tipo: TipoReporte, seleccionado: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val fondo = if (seleccionado) tipo.background else SurfaceContainerLowest
    val contenido = if (seleccionado) tipo.foreground else OnSurfaceVariant
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(fondo)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(iconoPara(tipo), null, tint = contenido, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(6.dp))
        Text(tipo.etiqueta, style = LabelCapsSm, color = contenido, maxLines = 1)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicarComunidadSheet(onDismiss: () -> Unit) {
    var tipo by remember { mutableStateOf(TipoReporte.ALERTA) }
    var descripcion by remember { mutableStateOf("") }
    val dictado = com.example.rutautpnative.ui.components.rememberDictadoVoz()
    var showSuccess by remember { mutableStateOf(false) }

    //----Foto y ubicación (demo: solo viven en el estado, no se suben ni persisten)----
    val context = LocalContext.current
    var foto by remember { mutableStateOf<Bitmap?>(null) }
    val abrirSelectorFoto = rememberSelectorFoto(titulo = "Añadir foto") { foto = it }
    var ubicacion by remember { mutableStateOf<LatLng?>(null) }
    var direccionUbicacion by remember { mutableStateOf<String?>(null) }
    var mostrarPickerUbicacion by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = AppSurface) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            //----Barra superior: Cancelar----
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) {
                    Text(L.t("Cancelar", "Cancel"), style = BodyMdMedium, color = OnSurfaceVariant)
                }
            }

            //----Encabezado----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(PrimaryFixed), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Group, null, tint = AppPrimary, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(L.t("Publicar en la comunidad", "Post to the community"), style = HeadlineMd, color = OnSurface)
                    Text(L.t("Comparte algo útil con otros estudiantes", "Share something useful with other students"), style = BodySm, color = OnSurfaceVariant)
                }
            }
            Spacer(Modifier.height(20.dp))

            //----Selector de tipo (4 tarjetas)----
            Text(L.t("TIPO", "TYPE"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TipoReporte.entries.forEach { t ->
                    TipoCard(
                        tipo = t,
                        seleccionado = tipo == t,
                        onClick = { tipo = t },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            //----Detalle contextual----
            Spacer(Modifier.height(12.dp))
            Text(detallePara(tipo), style = BodySm, color = OnSurfaceVariant)
            Spacer(Modifier.height(16.dp))

            //----Descripción con contador regresivo y truncado----
            Text(L.t("DESCRIPCIÓN", "DESCRIPTION"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val restantes = MAX_CARACTERES - descripcion.length
            OutlinedTextField(
                value = descripcion,
                onValueChange = { nuevo ->
                    descripcion = nuevo.take(MAX_CARACTERES) // trunca lo pegado de más
                },
                placeholder = { Text(placeholderPara(tipo), style = BodySm) },
                // Tocar el campo para escribir corta el dictado: el teclado manda.
                modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) dictado.detener() },
                minLines = 4,
                maxLines = 7,
                shape = RoundedCornerShape(12.dp),
                supportingText = {
                    Text(
                        "$restantes / $MAX_CARACTERES",
                        style = LabelCapsSm,
                        color = if (restantes <= 20) AppError else OnSurfaceVariant
                    )
                }
            )

            //----Dictado por voz (a6e75ab de iOS): se añade al final de lo escrito----
            Spacer(Modifier.height(4.dp))
            com.example.rutautpnative.ui.components.FilaDictado(dictado, descripcion, MAX_CARACTERES) { descripcion = it }

            //----Chips de sugerencia rápida (solo si está vacío)----
            val chips = chipsPara(tipo)
            if (descripcion.isBlank() && chips.isNotEmpty() && !dictado.escuchando) {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chips.forEach { chip ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(SurfaceContainerHigh)
                                .clickable { descripcion = chip }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(chip, style = BodyXsMedium, color = OnSurfaceVariant)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            //----FOTO (OPCIONAL)----
            // Sin foto: fila tocable que abre el selector Cámara/Galería.
            // Con foto: vista previa de 180dp con botón "✕" para quitarla.
            Text(L.t("FOTO (OPCIONAL)", "PHOTO (OPTIONAL)"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val bitmap = foto
            if (bitmap == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceContainerHigh)
                        .clickable { abrirSelectorFoto() }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Filled.AddAPhoto, null, tint = OnSurfaceVariant, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(L.t("Añadir foto", "Add photo"), style = BodyMdMedium, color = OnSurface)
                        Text(L.t("Toma una foto o elige de tu galería", "Take a photo or choose from your gallery"), style = BodySm, color = OnSurfaceVariant)
                    }
                }
            } else {
                // Vista previa (la foto NO se sube ni persiste: solo estado del formulario).
                Box(modifier = Modifier.fillMaxWidth().height(180.dp)) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = L.t("Foto adjunta", "Attached photo"),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable { foto = null },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            //----UBICACIÓN (OPCIONAL)----
            // Igual que la foto: vacía → fila "Añadir ubicación"; con dato →
            // dirección legible (geocodificación inversa) con editar/quitar.
            Text(L.t("UBICACIÓN (OPCIONAL)", "LOCATION (OPTIONAL)"), style = LabelCapsMd, color = OnSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val ubic = ubicacion
            if (ubic == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceContainerHigh)
                        .clickable { mostrarPickerUbicacion = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Filled.LocationOn, null, tint = OnSurfaceVariant, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(L.t("Añadir ubicación", "Add location"), style = BodyMdMedium, color = OnSurface)
                        Text(L.t("Marca el punto exacto en el mapa", "Mark the exact spot on the map"), style = BodySm, color = OnSurfaceVariant)
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceContainerLow)
                        .clickable { mostrarPickerUbicacion = true } // tocar = editar
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Filled.LocationOn, null, tint = AppPrimary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        direccionUbicacion ?: "%.4f, %.4f".format(ubic.latitude, ubic.longitude),
                        style = BodyMd,
                        color = OnSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.Filled.Edit, "Editar", tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(14.dp))
                    Icon(
                        Icons.Filled.Close, "Quitar", tint = OnSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable {
                                ubicacion = null
                                direccionUbicacion = null
                            }
                    )
                }
            }
            Spacer(Modifier.height(20.dp))

            //----Botón Publicar (gradiente del color tertiary)----
            val habilitado = descripcion.trim().isNotEmpty()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (habilitado) Brush.horizontalGradient(listOf(Tertiary, TertiaryFixedDim))
                        else Brush.horizontalGradient(listOf(SurfaceContainerHigh, SurfaceContainerHigh))
                    )
                    .clickable(enabled = habilitado) { showSuccess = true },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    L.t("Publicar", "Post"),
                    style = HeadlineSm,
                    color = if (habilitado) Color.White else OnSurfaceVariant
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    // (El selector de foto cámara/galería vive compartido en
    //  ui/components/SelectorFoto.kt, via rememberSelectorFoto)

    //----Selector de ubicación a pantalla completa----
    if (mostrarPickerUbicacion) {
        MapaUbicacionPicker(
            inicial = ubicacion,
            onConfirmar = { punto ->
                ubicacion = punto
                // Geocodificación inversa para mostrar dirección legible.
                // Geocoder nativo: gratis, sin API key. Respaldo: coordenada cruda.
                scope.launch { direccionUbicacion = geocodificar(context, punto) }
            },
            onCerrar = { mostrarPickerUbicacion = false }
        )
    }

    //----Confirmación de publicación (demo: no se inserta nada en el feed)----
    // Igual que en iOS: solo muestra el éxito y al tocar "Listo" cierra TODO.
    if (showSuccess) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(L.t("Publicado en la comunidad", "Posted to the community")) },
            text = { Text(L.t("Gracias por aportar a la comunidad UTP.", "Thanks for contributing to the UTP community.")) },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text(L.t("Listo", "Done"), style = BodyMdMedium, color = AppPrimary)
                }
            }
        )
    }
}
