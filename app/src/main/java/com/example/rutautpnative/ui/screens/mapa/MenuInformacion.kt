package com.example.rutautpnative.ui.screens.mapa

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.BuildConfig
import com.example.rutautpnative.ui.components.*
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import java.text.Normalizer
import java.util.Locale

//----Soporte (SoporteSheet de iOS)----
// Preguntas frecuentes con buscador. Funcionan sin conexión.

private data class PreguntaAyuda(val id: Int, val icono: ImageVector, val titulo: String, val respuesta: String)

private fun preguntasAyuda() = listOf(
    PreguntaAyuda(0, Icons.Outlined.ReportProblem, L.t("¿Cómo reporto un incidente?", "How do I report an incident?"),
        L.t("Toca el botón REPORTAR en el mapa o en Seguridad y describe la situación.", "Tap the REPORT button on the map or in Safety and describe the situation.") +
            "\n\n" + L.t("En esta versión de prueba, los reportes no se envían a un servidor.", "In this trial version, reports are not sent to a server.")),
    PreguntaAyuda(1, Icons.Outlined.BookmarkBorder, L.t("¿Cómo guardo un lugar?", "How do I save a place?"),
        L.t("En la pantalla de Guardado, presiona + Añadir y completa los datos.", "In the Saved screen, tap + Add and fill in the details.")),
    PreguntaAyuda(2, Icons.Outlined.LocationOn, L.t("¿Cómo cambio mi destino?", "How do I change my destination?"),
        L.t("En el mapa, toca un chip (tu sede, Centro, Huanchaco o tus lugares guardados) para cambiar rápido. Elige tu sede en Ajustes.",
            "On the map, tap a chip (your workplace, Downtown, Huanchaco or your saved places) to switch quickly. Choose your workplace in Settings.")),
    PreguntaAyuda(3, Icons.Outlined.Sync, L.t("¿Cómo actualizo una ruta?", "How do I refresh a route?"),
        L.t("El catálogo de líneas y paraderos viene incluido en la app. Sus cambios llegan con las actualizaciones de la app.",
            "The route and stop catalog is included in the app. Changes arrive with app updates."))
)

/** Sin mayúsculas ni tildes, para buscar «como» y encontrar «¿Cómo…?». */
private fun normalizar(texto: String): String =
    Normalizer.normalize(texto.lowercase(Locale.forLanguageTag(L.codigo)), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

@Composable
internal fun SoporteSheet(onDismiss: () -> Unit) {
    var busqueda by remember { mutableStateOf("") }
    var abierta by remember { mutableStateOf<Int?>(null) }
    val reducir = reducirMovimiento()
    val foco = LocalFocusManager.current
    val consulta = busqueda.trim()
    val preguntas = preguntasAyuda().filter { p -> consulta.isEmpty() || listOf(p.titulo, p.respuesta).any { normalizar(it).contains(normalizar(consulta)) } }
    HojaMenu(L.t("Soporte", "Support"), onDismiss, altoCompleto = true) {
        OutlinedTextField(busqueda, { busqueda = it }, singleLine = true,
            placeholder = { Text(L.t("Buscar en la ayuda", "Search help")) },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = { if (busqueda.isNotEmpty()) IconButton(onClick = { busqueda = "" }) { Icon(Icons.Filled.Close, L.t("Borrar búsqueda", "Clear search")) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onSearch = { foco.clearFocus() }),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = SuperficieAgrupada, focusedContainerColor = SuperficieAgrupada),
            modifier = Modifier.fillMaxWidth())
        if (consulta.isEmpty()) Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Headphones, null, tint = OnSurfaceVariant, modifier = Modifier.size(32.dp))
            Text(L.t("¿En qué te ayudamos?", "How can we help?"), style = HeadlineMd, color = OnSurface, modifier = Modifier.semantics { heading() })
            Text(L.t("Encuentra respuestas para usar la app y moverte por Trujillo.", "Find answers about using the app and getting around Trujillo."),
                style = BodySm, color = OnSurfaceVariant)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SeccionMenu(cabecera = L.t("Preguntas frecuentes", "Frequently asked questions")) {
                if (preguntas.isEmpty()) Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(L.t("No encontramos respuestas", "No answers found"), style = HeadlineXs, color = OnSurface)
                    Text(L.t("Prueba con otra palabra o borra la búsqueda.", "Try another word or clear the search."), style = BodySm, color = OnSurfaceVariant)
                } else preguntas.forEachIndexed { i, pregunta ->
                    val expandida = abierta == pregunta.id
                    Column {
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            .clickable(role = Role.Button) { abierta = if (expandida) null else pregunta.id }
                            .semantics { stateDescription = if (expandida) L.t("Expandido", "Expanded") else L.t("Contraído", "Collapsed") }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(pregunta.icono, null, tint = OnSurfaceVariant, modifier = Modifier.size(22.dp))
                            Text(pregunta.titulo, style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                            Icon(if (expandida) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = AcentoInterfaz)
                        }
                        AnimatedVisibility(expandida, enter = if (reducir) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.expandVertically(),
                            exit = if (reducir) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.shrinkVertically()) {
                            Text(pregunta.respuesta, style = BodyMd, color = OnSurfaceVariant,
                                modifier = Modifier.padding(start = 50.dp, end = 16.dp, bottom = 14.dp))
                        }
                    }
                    if (i < preguntas.lastIndex) DivisorSeccion(50)
                }
            }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.WifiOff, null, tint = OnSurfaceVariant, modifier = Modifier.size(16.dp))
                Column {
                    Text(L.t("Ayuda sin conexión", "Offline help"), style = BodyXsMedium, color = OnSurfaceVariant)
                    Text(L.t("Puedes consultar estas respuestas aunque no tengas internet.", "You can read these answers even without an internet connection."),
                        style = BodyXs, color = OnSurfaceVariant)
                }
            }
        }
    }
}

//----Sobre Nosotros (SobreNosotrosSheet de iOS)----

@Composable
internal fun SobreNosotrosSheet(onDismiss: () -> Unit) {
    val contexto = LocalContext.current
    HojaMenu(L.t("Sobre Nosotros", "About Us"), onDismiss, altoCompleto = true) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(76.dp).clip(RoundedCornerShape(22.dp)).background(SuperficieAgrupada), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.DirectionsBus, null, tint = OnSurface, modifier = Modifier.size(38.dp))
            }
            Text("Ruta UTP Trujillo", style = HeadlineMd, color = OnSurface, modifier = Modifier.semantics { heading() })
            Text(L.t("Tu ciudad, más cerca.", "Your city, closer."), style = BodySm, color = OnSurfaceVariant)
            Text(L.f("Versión {0}", "Version {0}", BuildConfig.VERSION_NAME), style = BodyXs, color = OnSurfaceVariant)
        }
        SeccionMenu(cabecera = L.t("Sobre la app", "About the app")) {
            Text(L.t("Aplicación prototipo de movilidad en Trujillo para estudiantes y colaboradores. Permite elegir una sede de trabajo, buscar rutas de micros y combis, guardar lugares y consultar reportes comunitarios y seguimiento.",
                "Prototype mobility app in Trujillo for students and employees. Choose a workplace, find bus and van routes, save places, and view community reports and tracking."),
                style = BodySm, color = OnSurfaceVariant, modifier = Modifier.padding(16.dp))
            DivisorSeccion()
            FuncionApp(Icons.Outlined.Map, L.t("Rutas", "Routes"), L.t("Explora líneas y paraderos para planificar tu viaje.", "Explore routes and stops to plan your trip."))
            DivisorSeccion(52)
            FuncionApp(Icons.Outlined.BookmarkBorder, L.t("Guardado", "Saved"), L.t("Ten a mano tus lugares y líneas favoritas.", "Keep your favorite places and routes close at hand."))
            DivisorSeccion(52)
            FuncionApp(Icons.Outlined.LocationOn, L.t("Tu viaje", "Your trip"), L.t("Sigue tu avance durante el recorrido.", "Follow your progress along the route."))
        }
        SeccionMenu(cabecera = L.t("Equipo de desarrollo", "Development team")) {
            Credito(L.t("Diseño y desarrollo", "Design and development"), "Universidad Tecnológica del Perú S.A.C")
            DivisorSeccion()
            Credito(L.t("Institución", "Institution"), "Universidad Tecnológica del Perú")
            DivisorSeccion()
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .clickable(role = Role.Button) { runCatching { contexto.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.flaticon.com/uicons"))) } }
                .semantics(mergeDescendants = true) { contentDescription = L.t("Iconos de negocios por Flaticon", "Business icons by Flaticon") }
                .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Uicons by Flaticon", style = BodyMd, color = AcentoInterfaz, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun FuncionApp(icono: ImageVector, titulo: String, detalle: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icono, null, tint = OnSurfaceVariant, modifier = Modifier.size(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(titulo, style = BodyMd, color = OnSurface)
            Text(detalle, style = BodySm, color = OnSurfaceVariant)
        }
    }
}

@Composable
private fun Credito(rol: String, nombre: String) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(rol, style = BodyXs, color = OnSurfaceVariant)
        Text(nombre, style = BodyMd, color = OnSurface)
    }
}

//----Cerrar sesión (CerrarSesionSheet de iOS)----
// Hoja con la carita que late y, al confirmar, una alerta final.

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CerrarSesionSheet(onCancelar: () -> Unit, onConfirmar: () -> Unit) {
    var confirmar by remember { mutableStateOf(false) }
    val reducir = reducirMovimiento()
    val escala = if (reducir) 1f else rememberInfiniteTransition(label = "llanto").animateFloat(1f, 1.1f,
        infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "escala").value
    ModalBottomSheet(onDismissRequest = onCancelar, containerColor = AppSurface) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Box(Modifier.padding(top = 16.dp).size(140.dp).clip(CircleShape).background(AppPrimary.copy(alpha = .10f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.SentimentDissatisfied, null, tint = AcentoInterfaz, modifier = Modifier.size(80.dp).scale(escala))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(L.t("¿Te vas?", "Leaving already?"), style = DisplayLg, color = OnSurface, modifier = Modifier.semantics { heading() })
                Text(L.t("Lamentamos verte partir. Puedes volver cuando quieras.", "We hate to see you go. You can come back whenever you want."),
                    style = BodyMd, color = OnSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { confirmar = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryFill, contentColor = OnPrimaryFill)) {
                    Text(L.t("Sí, cerrar sesión", "Yes, log out"), style = HeadlineSm)
                }
                TextButton(onClick = onCancelar, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
                    Text(L.t("Cancelar", "Cancel"), style = BodyMdMedium, color = OnSurfaceVariant)
                }
            }
        }
    }
    if (confirmar) AlertDialog(onDismissRequest = { confirmar = false },
        title = { Text(L.t("Cerrar sesión", "Log out")) },
        text = { Text(L.t("Tendrás que volver a iniciar sesión para usar la app.", "You will need to sign in again to use the app.")) },
        confirmButton = { TextButton(onClick = { confirmar = false; onConfirmar() }) { Text(L.t("Cerrar sesión", "Log out"), color = AppError) } },
        dismissButton = { TextButton(onClick = { confirmar = false }) { Text(L.t("Cancelar", "Cancel")) } })
}
