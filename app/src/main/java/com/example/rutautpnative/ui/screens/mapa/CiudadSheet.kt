package com.example.rutautpnative.ui.screens.mapa

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.ui.components.DivisorSeccion
import com.example.rutautpnative.ui.components.HojaMenu
import com.example.rutautpnative.ui.components.SeccionMenu
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*

//----Ciudad (CiudadSheet de iOS)----
// La app solo tiene datos GTFS de Trujillo: es la única ciudad seleccionable.
// Las demás se muestran bloqueadas («Próximamente») para comunicar la visión
// del producto sin prometer algo que aún no existe.
private val ciudadesProximas = listOf("Lima", "Chiclayo", "Piura", "Arequipa", "Cuzco")

@Composable
internal fun CiudadSheet(onDismiss: () -> Unit) {
    val contexto = LocalContext.current
    // Misma clave que @AppStorage("ciudadSeleccionada") de iOS.
    LaunchedEffect(Unit) {
        contexto.getSharedPreferences("rutautp.persistencia", Context.MODE_PRIVATE).edit()
            .putString("ciudadSeleccionada", "Trujillo").apply()
    }
    HojaMenu(L.t("Ciudad", "City"), onDismiss, altoCompleto = true) {
        SeccionMenu(pie = L.t("RutaUTP opera con datos de transporte de Trujillo. Estamos trabajando para llegar a más ciudades.",
            "RutaUTP runs on Trujillo transit data. We're working on more cities.")) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp)
                    .clearAndSetSemantics {
                        contentDescription = "Trujillo" + L.t(", ciudad actual", ", current city")
                        stateDescription = L.t("Rutas y paraderos activos", "Routes and stops active")
                        selected = true
                    },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Outlined.Apartment, null, tint = AcentoInterfaz, modifier = Modifier.size(28.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Trujillo", style = HeadlineMd, color = OnSurface)
                    Text(L.t("Rutas y paraderos activos", "Routes and stops active"), style = BodySm, color = OnSurfaceVariant)
                }
                Icon(Icons.Filled.Check, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
            }
        }
        SeccionMenu(cabecera = L.t("Próximamente", "Coming soon")) {
            ciudadesProximas.forEachIndexed { i, ciudad ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp)
                        .clearAndSetSemantics {
                            contentDescription = ciudad + L.t(", próximamente", ", coming soon")
                            stateDescription = L.t("Esta ciudad aún no está disponible", "This city is not available yet")
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(ciudad, style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                    Icon(Icons.Outlined.Lock, null, tint = OnSurfaceVariant.copy(alpha = .6f), modifier = Modifier.size(18.dp))
                }
                if (i < ciudadesProximas.lastIndex) DivisorSeccion()
            }
        }
    }
}
