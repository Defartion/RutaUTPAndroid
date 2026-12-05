package com.example.rutautpnative.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*

/** Idioma de la app (SelectorIdioma de iOS). Se aplica al instante y cierra la
 *  hoja; lo comparten el menú lateral, Perfil y la bienvenida. */
@Composable
fun SelectorIdiomaSheet(onCerrar: () -> Unit) {
    HojaMenu(L.t("Idioma", "Language"), onCerrar, altoCompleto = true) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp), verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(L.t("Elige el idioma de la app", "Choose the app language"), style = HeadlineMd, color = OnSurface,
                    modifier = Modifier.weight(1f).semantics { heading() })
                Icon(Icons.Outlined.Language, null, tint = AcentoInterfaz, modifier = Modifier.size(28.dp))
            }
            SeccionMenu(pie = L.t("Se aplica al instante y se recuerda en este dispositivo.", "Applies immediately and is remembered on this device.")) {
                Column(Modifier.selectableGroup()) {
                    L.idiomas.forEachIndexed { i, idioma ->
                        val elegido = L.codigo == idioma.codigo
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(elegido, role = Role.RadioButton) {
                                    AppHaptics.impacto()
                                    L.establecer(idioma.codigo)
                                    onCerrar()
                                }
                                .semantics { if (elegido) stateDescription = L.t("Idioma seleccionado", "Selected language") }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(idioma.nombre, style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                            if (elegido) Icon(Icons.Filled.Check, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
                        }
                        if (i < L.idiomas.lastIndex) DivisorSeccion()
                    }
                }
            }
        }
    }
}
