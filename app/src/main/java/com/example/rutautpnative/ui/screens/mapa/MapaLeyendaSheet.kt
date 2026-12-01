package com.example.rutautpnative.ui.screens.mapa

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.data.tracking.RouteChangesService
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.screens.colorMotivo
import com.example.rutautpnative.ui.screens.etiquetaMotivo
import com.example.rutautpnative.ui.screens.iconoMotivo
import com.example.rutautpnative.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapaLeyendaSheet(vm: MapaViewModel, onCerrar: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onCerrar, containerColor = AppSurface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(L.t("Leyenda del mapa", "Map legend"), style = HeadlineMd, modifier = Modifier.weight(1f))
                TextButton(onClick = onCerrar) { Text(L.t("Cerrar", "Close")) }
            }
            Text(L.t("Tú y tu destino", "You and your destination"), style = HeadlineSm)
            FilaLeyenda(L.t("Tu ubicación", "Your location"), L.t("Se mueve contigo.", "It moves with you.")) { PulsingUserMarker() }
            FilaLeyenda(L.t("Destino", "Destination"), L.t("El lugar que buscaste.", "The place you searched for.")) { Icon(Icons.Filled.Place, null, tint = AppPrimary) }
            FilaLeyenda(L.t("Mi punto", "My point"), L.t("Lo pones con el botón de marcador. Tócalo para quitarlo.", "You drop it with the marker button. Tap it to remove it.")) { Icon(Icons.Filled.LocationOn, null, tint = AppPrimary) }
            if (vm.utpComoReferencia) FilaLeyenda(L.t("Campus UTP Trujillo", "UTP Trujillo campus"), L.t("Referencia para tus rutas.", "Reference point for your routes.")) { MarcadorUTP() }
            else vm.sedeTrabajo?.let { sede -> FilaLeyenda(sede.nombre, L.t("Tu sede de trabajo.", "Your workplace.")) { MarcadorSedeTrabajo(sede) } }
            HorizontalDivider()
            Text(L.t("Transporte", "Transport"), style = HeadlineSm)
            FilaLeyenda(L.t("Micro o combi", "Bus or minibus"), L.t("La franja es el color de su línea y la flecha, hacia dónde va. Tócalo para ver su ficha.", "The stripe is its line's color and the arrow shows where it's heading. Tap it to see its details.")) { BusMarker3D("M-34", AppPrimary, 45.0, false) }
            FilaLeyenda(L.t("Ocupación", "Occupancy"), L.f("En las tarjetas: {0}, {1} o {2}. El rojo indica que va lleno.", "On the cards: {0}, {1} or {2}. Red means it's full.",
                L.t("Vacío", "Empty"), L.t("Con espacio", "Room available"), L.t("Lleno", "Full"))) { Icon(Icons.Filled.People, null, tint = AppError) }
            HorizontalDivider()
            Text(L.t("Tu ruta", "Your route"), style = HeadlineSm)
            FilaLeyenda(L.t("Tramo en micro", "Bus leg"), L.t("Línea continua del color de la línea.", "Solid line in the line's color.")) { Text("━━━━", color = AppPrimary) }
            FilaLeyenda(L.t("Tramo a pie", "Walking leg"), L.t("Línea punteada.", "Dotted line.")) { Text("······", color = Secondary) }
            FilaLeyenda(L.t("Sube aquí", "Board here"), L.t("Paradero donde tomas el micro.", "Stop where you take the bus.")) { MarcadorParada("1", L.t("SUBE", "BOARD"), Secondary) }
            FilaLeyenda(L.t("Baja aquí", "Get off here"), L.t("Paradero donde bajas. Es naranja si luego cambias de línea.", "Stop where you get off. It's orange if you change lines next.")) { MarcadorParada("2", L.t("BAJA", "EXIT"), AppPrimary) }
            FilaLeyenda(L.t("Cambia de línea", "Change lines"), L.t("Paradero donde subes a la segunda línea. Lleva su color.", "Stop where you board the second line. It has that line's color.")) { MarcadorParada("3", L.t("CAMBIA", "CHANGE"), Color(0xFF4F46A5)) }
            HorizontalDivider()
            Text(L.t("Avisos de la comunidad", "Community reports"), style = HeadlineSm)
            RouteChangesService.MotivoCambio.entries.forEach { motivo ->
                FilaLeyenda(etiquetaMotivo(motivo)) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(colorMotivo(motivo)), contentAlignment = Alignment.Center) {
                        Icon(iconoMotivo(motivo), null, tint = Color.White)
                    }
                }
            }
            FilaLeyenda(L.t("Aviso con el mapa alejado", "Report when zoomed out"), L.t("Acerca el mapa para ver su icono.", "Zoom in to see its icon.")) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(colorMotivo(RouteChangesService.MotivoCambio.DESVIO)))
            }
            FilaLeyenda(L.t("Calle por la que va ahora", "Street it now takes")) { Text("━━━━", color = Color(0xFF075DB5)) }
            FilaLeyenda(L.t("Tramo que deja de recorrer", "Stretch it no longer covers")) { Text("– – –", color = AppError) }
            Text(L.t("Tócalos para ver qué líneas cambian.", "Tap them to see which lines change."), style = BodyXs, color = OnSurfaceVariant)
            HorizontalDivider()
            Text(L.t("Negocios y lugares", "Businesses and places"), style = HeadlineSm)
            FilaLeyenda(L.t("Negocio con cupón", "Business with a coupon"), L.t("Lleva un ticket y se balancea mientras el cupón de demostración está vigente.", "It has a ticket and sways while the demo coupon is valid.")) { Icon(Icons.Filled.ConfirmationNumber, null, tint = AppPrimary) }
            FilaLeyenda(L.t("Negocio sin cupón", "Business without a coupon"), L.t("Ahora no tiene un cupón vigente.", "It has no valid coupon right now.")) { Icon(Icons.Filled.Store, null, tint = OnSurfaceVariant) }
            FilaLeyenda(L.t("Lugar de Google Maps", "Google Maps place"), L.t("Local cerca de tu ruta. Es más pequeño y no se mueve.", "A place near your route. It's smaller and doesn't move.")) { Icon(Icons.Filled.Restaurant, null, tint = OnSurfaceVariant) }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun FilaLeyenda(titulo: String, detalle: String = "", simbolo: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.widthIn(min = 64.dp), contentAlignment = Alignment.Center) { simbolo() }
        Column(Modifier.weight(1f)) {
            Text(titulo, style = BodyMdMedium, color = OnSurface)
            if (detalle.isNotBlank()) Text(detalle, style = BodySm, color = OnSurfaceVariant)
        }
    }
}
