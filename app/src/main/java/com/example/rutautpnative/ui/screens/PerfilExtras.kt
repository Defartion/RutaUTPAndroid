package com.example.rutautpnative.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.*
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.SettingsAccessibility
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.example.rutautpnative.data.ConectividadService
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.ResultadoCatalogo
import com.example.rutautpnative.data.gtfs.TransporteApp
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*

//----Modo offline y ayuda de accesibilidad (Fase de perfil completo)----

/// Modo offline (OfflineMapSheet de iOS): estado real de la conexión, el
/// interruptor, lo que hay guardado en el teléfono y qué funciona sin red.
@Composable
fun OfflineMapSheet(onCerrar: () -> Unit) {
    val contexto = LocalContext.current
    val manual by ConectividadService.manual.collectAsState()
    val red by ConectividadService.estado.collectAsState()
    val vista = LocalView.current
    var comprobando by remember { mutableStateOf(true) }
    var numeroRutas by remember { mutableIntStateOf(0) }
    var numeroParaderos by remember { mutableIntStateOf(0) }
    var revision by remember { mutableIntStateOf(0) }
    var resultado by remember { mutableStateOf<ResultadoCatalogo?>(null) }
    val lugares by com.example.rutautpnative.data.LugaresStore.observar().collectAsState(initial = emptyList())
    val lineas by com.example.rutautpnative.data.LineasGuardadasStore.observar().collectAsState(initial = emptyList())
    val contacto = com.example.rutautpnative.data.ContactosEmergenciaStore.ocupada(0)
    val errorCarga = if (resultado == ResultadoCatalogo.Error) L.t("No se pudieron cargar las rutas. Vuelve a intentarlo.", "Couldn't load routes. Try again.") else null
    val carpeta = if (TransporteApp.busesUTPActivos) "gtfs-utp" else "gtfs"
    LaunchedEffect(revision, carpeta) {
        comprobando = true
        resultado = GTFSRepository.resultadoRutas(reintentar = revision > 0, carpeta = carpeta)
        val rutas = (resultado as? ResultadoCatalogo.Disponible)?.rutas.orEmpty()
        numeroRutas = rutas.size
        numeroParaderos = rutas.flatMap { it.paraderos }.distinctBy { it.id }.size
        comprobando = false
    }
    // Tipo de conexión y si es de datos limitados, como NWPathMonitor en iOS.
    val capacidades = remember(red) {
        runCatching {
            val gestor = contexto.getSystemService(android.net.ConnectivityManager::class.java)
            gestor.getNetworkCapabilities(gestor.activeNetwork)
        }.getOrNull()
    }
    val (titulo, detalle, icono, color) = when {
        red == ConectividadService.Estado.COMPROBANDO -> Cuatro(L.t("Comprobando conexión…", "Checking connection…"),
            L.t("Mientras tanto, la app funciona con normalidad.", "The app works normally meanwhile."), Icons.Filled.Language, OnSurfaceVariant)
        red == ConectividadService.Estado.SIN_CONEXION -> Cuatro(L.t("Sin conexión", "No connection"),
            L.t("La app usa los datos guardados en este teléfono.", "The app uses the data stored on this phone."), Icons.Filled.WifiOff, AppError)
        manual -> Cuatro(L.t("Modo offline activado", "Offline mode on"),
            L.t("Hay conexión, pero la app usa solo los datos de este teléfono.", "You're connected, but the app only uses data on this phone."), Icons.Filled.WifiOff, AcentoInterfaz)
        else -> {
            val wifi = capacidades?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
            val movil = capacidades?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) == true
            val limitados = capacidades?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false
            Cuatro(when { wifi -> L.t("Conectado por Wi-Fi", "Connected via Wi-Fi"); movil -> L.t("Conectado por datos móviles", "Connected via mobile data")
                    else -> L.t("Conectado a internet", "Connected to the internet") },
                if (limitados) L.t("Conexión con datos limitados: el Modo offline te ayuda a ahorrarlos.", "Limited data connection: Offline mode helps you save data.")
                else L.t("Si pierdes la señal, la app pasa sola a los datos del teléfono.", "If you lose signal, the app switches to on-device data automatically."),
                when { wifi -> Icons.Filled.Wifi; movil -> Icons.Filled.CellTower; else -> Icons.Filled.Language }, AcentoInterfaz)
        }
    }
    com.example.rutautpnative.ui.components.HojaMenu(L.t("Modo offline", "Offline mode"), onCerrar, textoCerrar = L.t("Listo", "Done")) {
        com.example.rutautpnative.ui.components.SeccionMenu {
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(icono, null, tint = color, modifier = Modifier.size(28.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(titulo, style = HeadlineXs, color = OnSurface)
                    Text(detalle, style = BodySm, color = OnSurfaceVariant)
                }
            }
        }
        com.example.rutautpnative.ui.components.SeccionMenu(pie = L.t("Úsalo con mala señal o para ahorrar datos: el Mapa deja de consultar Google Maps, busca entre paraderos y lugares guardados y estima las caminatas al instante. Si pierdes la conexión, se aplica solo.",
            "Use it with poor signal or to save data: the Map stops querying Google Maps, searches stops and saved places, and estimates walks instantly. If you lose your connection, it applies automatically.")) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(value = manual, role = Role.Switch) { activo ->
                ConectividadService.establecerManual(activo)
                vista.announceForAccessibility(if (activo) L.t("Modo offline activado", "Offline mode on") else L.t("Modo offline desactivado.", "Offline mode off."))
            }.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.WifiOff, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
                Text(L.t("Modo offline", "Offline mode"), style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                Switch(manual, onCheckedChange = null)
            }
        }
        com.example.rutautpnative.ui.components.SeccionMenu(cabecera = L.t("Guardado en este teléfono", "Stored on this phone"),
            pie = when {
                errorCarga != null -> errorCarga
                !comprobando && numeroRutas == 0 && TransporteApp.rutasUTPPendientes -> TransporteApp.mensajePendiente
                else -> L.t("Los recorridos y paraderos vienen incluidos en la app; no hace falta descargarlos.", "Routes and stops ship with the app; there's nothing to download.")
            }) {
            FilaDatoOffline(Icons.Filled.DirectionsBus, L.t("Rutas y recorridos", "Routes"), if (comprobando) null else "$numeroRutas")
            com.example.rutautpnative.ui.components.DivisorSeccion(50)
            FilaDatoOffline(Icons.Filled.Place, L.t("Paraderos para buscar", "Searchable stops"), if (comprobando) null else "$numeroParaderos")
            com.example.rutautpnative.ui.components.DivisorSeccion(50)
            FilaDatoOffline(Icons.Filled.Bookmark, L.t("Lugares guardados", "Saved places"), "${lugares.size}")
            com.example.rutautpnative.ui.components.DivisorSeccion(50)
            FilaDatoOffline(Icons.Filled.Route, L.t("Líneas guardadas", "Saved lines"), "${lineas.size}")
            com.example.rutautpnative.ui.components.DivisorSeccion(50)
            FilaDatoOffline(Icons.Filled.HowToReg, L.t("Contacto de emergencia", "Emergency contact"),
                if (contacto) L.t("Configurado", "Set up") else L.t("Sin configurar", "Not set up"))
        }
        if (errorCarga != null) OutlinedButton(onClick = { revision++ }, modifier = Modifier.heightIn(min = 44.dp)) { Text(L.t("Reintentar", "Retry"), color = AcentoInterfaz) }
        com.example.rutautpnative.ui.components.SeccionMenu(cabecera = L.t("Funciona sin conexión", "Works offline")) {
            FuncionOffline(Icons.Filled.Search, L.t("Buscar destino entre paraderos y lugares guardados", "Search for a destination among stops and saved places"))
            com.example.rutautpnative.ui.components.DivisorSeccion(50)
            FuncionOffline(Icons.Filled.DirectionsBus, L.t("Calcular la ruta en micro con los recorridos del teléfono", "Plan the bus route with the routes on this phone"))
            com.example.rutautpnative.ui.components.DivisorSeccion(50)
            FuncionOffline(Icons.AutoMirrored.Filled.DirectionsWalk, L.t("Estimar la caminata en línea recta", "Estimate the walk in a straight line"))
            com.example.rutautpnative.ui.components.DivisorSeccion(50)
            FuncionOffline(Icons.Filled.Archive, L.t("Ver tus lugares, líneas y respaldos guardados", "View your saved places, lines and backups"))
            com.example.rutautpnative.ui.components.DivisorSeccion(50)
            FuncionOffline(Icons.Filled.Phone, L.t("Llamar al 105 o a tu contacto de emergencia (usa la red telefónica)", "Call 105 or your emergency contact (uses the phone network)"))
        }
        com.example.rutautpnative.ui.components.SeccionMenu(cabecera = L.t("Necesita conexión", "Requires a connection"),
            pie = L.t("El mapa base de Google solo se muestra si ya está en caché. La app no descarga mapas para usarlos sin conexión.",
                "Google's base map only appears if it's already cached. The app doesn't download maps for offline use.")) {
            FuncionOffline(Icons.Filled.Map, L.t("Buscar direcciones y lugares en Google Maps", "Search addresses and places in Google Maps"))
            com.example.rutautpnative.ui.components.DivisorSeccion(50)
            FuncionOffline(Icons.AutoMirrored.Filled.DirectionsWalk, L.t("Indicaciones de caminata calle por calle", "Street-by-street walking directions"))
            com.example.rutautpnative.ui.components.DivisorSeccion(50)
            FuncionOffline(Icons.Filled.MedicalServices, L.t("Comisarías, salud y bomberos cercanos", "Nearby police, healthcare and fire stations"))
            com.example.rutautpnative.ui.components.DivisorSeccion(50)
            FuncionOffline(Icons.Filled.Campaign, L.t("Alertas de cambios de ruta", "Route change alerts"))
        }
    }
}

private data class Cuatro<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
private fun FilaDatoOffline(icono: androidx.compose.ui.graphics.vector.ImageVector, titulo: String, valor: String?) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icono, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
        Text(titulo, style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
        if (valor != null) Text(valor, style = BodyMd.copy(fontFeatureSettings = "tnum"), color = OnSurfaceVariant)
        else CircularProgressIndicator(Modifier.size(16.dp).semantics { contentDescription = L.t("Comprobando", "Checking") }, strokeWidth = 2.dp)
    }
}

@Composable
private fun FuncionOffline(icono: androidx.compose.ui.graphics.vector.ImageVector, texto: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icono, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
        Text(texto, style = BodyMd, color = OnSurface)
    }
}

/// Ayuda de accesibilidad (puerto del VoiceOverHelpSheet, adaptado a TalkBack):
/// estado real del lector de pantalla, pasos de activación, gestos y acceso
/// directo a los Ajustes de accesibilidad de Android.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AyudaAccesibilidadSheet(onCerrar: () -> Unit) {
    val contexto = LocalContext.current
    val talkbackActivo = remember { talkbackHabilitado(contexto) }

    ModalBottomSheet(onDismissRequest = onCerrar, containerColor = AppSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(L.t("Ayuda de TalkBack", "TalkBack help"), style = HeadlineSm, color = OnSurface, modifier = Modifier.weight(1f))
                TextButton(onClick = onCerrar) { Text(L.t("Cerrar", "Close")) }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.Accessibility, null, tint = AppPrimary, modifier = Modifier.size(22.dp))
                Text(
                    if (talkbackActivo) L.t("TalkBack está activado", "TalkBack is on")
                    else L.t("TalkBack está desactivado", "TalkBack is off"),
                    style = BodyMdMedium, color = AppPrimary
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                L.t(
                    "TalkBack describe los controles y lee la pantalla. La activación se realiza en Android; esta app mantiene sus controles accesibles aunque TalkBack esté apagado.",
                    "TalkBack describes controls and reads the screen. You turn it on in Android; this app keeps its controls accessible even when TalkBack is off."
                ),
                style = BodySm, color = OnSurfaceVariant
            )
            Spacer(Modifier.height(18.dp))

            Text(L.t("Activación en tu teléfono", "Turn it on on your phone"), style = BodyMdMedium, color = OnSurface)
            Spacer(Modifier.height(8.dp))
            val pasos = listOf(
                L.t("Abre Ajustes en tu teléfono.", "Open Settings on your phone."),
                L.t("Entra en Accesibilidad y luego en TalkBack.", "Go to Accessibility, then TalkBack."),
                L.t("Activa o desactiva TalkBack con su interruptor.", "Use the switch to turn TalkBack on or off.")
            )
            pasos.forEachIndexed { i, paso ->
                Text("${i + 1}. $paso", style = BodySm, color = OnSurface, modifier = Modifier.padding(vertical = 2.dp))
            }
            Text(
                L.t(
                    "También puedes mantener pulsados los botones de volumen para activarlo o desactivarlo.",
                    "You can also press and hold both volume buttons to turn it on or off."
                ),
                style = BodyXs, color = OnSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(Modifier.height(18.dp))

            Text(L.t("Cómo navegar", "How to navigate"), style = BodyMdMedium, color = OnSurface)
            Spacer(Modifier.height(8.dp))
            listOf(
                L.t("Explorar", "Explore") to
                    L.t("Desliza un dedo a derecha o izquierda para recorrer los controles.", "Swipe one finger right or left to move between controls."),
                L.t("Activar un control", "Activate a control") to
                    L.t("Después de escucharlo, toca dos veces en cualquier parte de la pantalla.", "After hearing it, double-tap anywhere on the screen."),
                L.t("Desplazar una lista", "Scroll a list") to
                    L.t("Desliza con dos dedos para ver más contenido.", "Swipe with two fingers to scroll."),
                L.t("Acciones adicionales", "Additional actions") to
                    L.t("En controles con acciones, el menú de TalkBack permite elegir opciones como abrir un reporte o mover un punto del mapa.", "On controls with actions, the TalkBack menu lets you choose options such as opening a report or moving a map point.")
            ).forEach { (titulo, texto) ->
                Text(titulo, style = BodySmMedium, color = OnSurface)
                Text(texto, style = BodyXs, color = OnSurfaceVariant)
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(10.dp))

            //----En RutaUTP: cómo se usan con TalkBack las funciones recientes (18cbd39 de iOS)----
            Text(L.t("En RutaUTP", "In RutaUTP"), style = BodyMdMedium, color = OnSurface,
                modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            listOf(
                L.t("Publicaciones de Comunidad", "Community posts") to
                    L.t("En Seguridad, elige una publicación y abre el menú de TalkBack para escuchar sus acciones: Me gusta, No me gusta, Comentar, Ver foto y Reportar publicación.",
                        "In Safety, choose a post and open the TalkBack menu to hear its actions: Like, Dislike, Comment, View photo and Report post."),
                L.t("Reportar una publicación", "Report a post") to
                    L.t("Dentro de la publicación, el botón Reportar abre los motivos: información falsa, derechos de autor o de imagen, ofensas, datos personales o spam. El motivo elegido se anuncia como seleccionado.",
                        "Inside the post, the Report button opens the reasons: false information, copyright or image rights, offensive content, personal information or spam. The chosen reason is announced as selected."),
                L.t("Ver una foto", "View a photo") to
                    L.t("Toca dos veces la foto para abrirla a pantalla completa. Usa las acciones Ampliar y Reducir del menú de TalkBack, y el botón Cerrar para salir.",
                        "Double-tap the photo to open it full screen. Use the Zoom in and Zoom out actions in the TalkBack menu, and the Close button to exit."),
                L.t("Cerca de ti", "Near you") to
                    L.t("En Seguridad, sección Ayuda, Comisarías, Salud y Bomberos abren un mapa con los lugares más cercanos y su distancia.",
                        "In Safety, Help section, Police stations, Healthcare and Fire stations open a map with the nearest places and their distance."),
                L.t("Sin conexión", "Offline") to
                    L.t("TalkBack avisa cuando se pierde o se recupera la conexión. Sin internet, el buscador del Mapa ofrece paraderos y lugares guardados. El Modo offline se activa en Perfil.",
                        "TalkBack tells you when the connection is lost or restored. Without internet, the Map search offers stops and saved places. Turn on Offline mode in Profile."),
                L.t("Respaldos guardados", "Saved backups") to
                    L.t("En Perfil, crea, importa, restaura o exporta copias de tus datos. En la lista, el botón Más opciones permite exportar o eliminar un respaldo.",
                        "In Profile, create, import, restore or export copies of your data. In the list, the More options button lets you export or delete a backup.")
            ).forEach { (titulo, texto) ->
                Text(titulo, style = BodySmMedium, color = OnSurface)
                Text(texto, style = BodyXs, color = OnSurfaceVariant)
                Spacer(Modifier.height(8.dp))
            }

            OutlinedButton(
                onClick = {
                    try {
                        contexto.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    } catch (e: Exception) {
                        // Sin actividad capaz de abrirlo: no rompe la hoja.
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.SettingsAccessibility, null, tint = AppPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(L.t("Abrir Ajustes de accesibilidad", "Open accessibility settings"), color = AppPrimary)
            }
        }
    }
}

/// Estado real del lector de pantalla: hay algun servicio de accesibilidad
/// con feedback hablado habilitado (TalkBack y equivalentes).
private fun talkbackHabilitado(contexto: Context): Boolean = try {
    val am = contexto.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
    am.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_SPOKEN).isNotEmpty()
} catch (e: Exception) {
    false
}
