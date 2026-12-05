package com.example.rutautpnative.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*

//----Hojas del menú lateral (NavigationStack + Form de iOS)----
// Hoja expandida con el título centrado y «Cerrar» a la derecha, y
// secciones agrupadas con cabecera y nota al pie, como los formularios de iOS.
// Con altoCompleto ocupa toda la pantalla aunque su contenido sea corto, como
// .presentationDetents([.large]) de iOS (hojas del menú lateral).

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaMenu(titulo: String, onCerrar: () -> Unit, textoCerrar: String? = null, altoCompleto: Boolean = false,
             contenido: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onCerrar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppBackground) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Text(titulo, style = HeadlineXs, color = OnSurface, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 88.dp).semantics { heading() }.then(recordarFocoDeTitulo(titulo)))
            TextButton(onClick = onCerrar, modifier = Modifier.align(Alignment.CenterEnd)) {
                Text(textoCerrar ?: L.t("Cerrar", "Close"), style = BodyMdMedium, color = AcentoInterfaz)
            }
        }
        Column(Modifier.fillMaxWidth().then(if (altoCompleto) Modifier.fillMaxHeight() else Modifier)
            .verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp), content = contenido)
    }
}

/** Sección agrupada: cabecera opcional, filas sobre tarjeta y nota al pie. */
@Composable
fun SeccionMenu(cabecera: String? = null, pie: String? = null, filas: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        cabecera?.let { Text(it, style = BodySm, color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() }) }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SuperficieAgrupada), content = filas)
        pie?.let { Text(it, style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp)) }
    }
}

@Composable
fun DivisorSeccion(inicio: Int = 16) {
    HorizontalDivider(Modifier.padding(start = inicio.dp), color = OutlineVariant.copy(alpha = .4f))
}

// onClick va al final: el bloque escrito tras la llamada, FilaPreferencia(...) { … },
// es la acción al tocar la fila. Con `final` en último lugar ese bloque se
// tomaba por el contenido del final de la fila y se ejecutaba en cada dibujo:
// Ajustes abría Notificaciones sola, y esta pedía el permiso o abría los
// ajustes de Android sin que se tocara nada, una y otra vez al volver.
/** Fila con icono, título, detalle opcional y flecha (FilaAjustes de iOS). */
@Composable
fun FilaPreferencia(icono: ImageVector, titulo: String, detalle: String? = null, flecha: Boolean = true,
    final: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button) { AppHaptics.impacto(); onClick() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icono, null, tint = AcentoInterfaz, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(titulo, style = BodyMd, color = OnSurface)
            detalle?.let { Text(it, style = BodySm, color = OnSurfaceVariant) }
        }
        final?.invoke()
        if (flecha && final == null) Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant.copy(alpha = .6f), modifier = Modifier.size(18.dp))
    }
}
