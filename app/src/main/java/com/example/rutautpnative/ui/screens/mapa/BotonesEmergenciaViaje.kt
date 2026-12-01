package com.example.rutautpnative.ui.screens.mapa

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.data.ContactosEmergenciaStore
import com.example.rutautpnative.ui.components.AppHaptics
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.screens.ContactoEmergenciaSheet
import com.example.rutautpnative.ui.screens.marcarTelefono
import com.example.rutautpnative.ui.theme.*

//----Llamadas a mano durante el viaje (BotonesEmergenciaViaje de iOS beacb63)----
// Círculos sobre «Mi ubicación»: el 105 en rojo y los contactos de emergencia.
// Reportar puede tardar demasiado ante un choque o un robo. Ambos abren la app
// Teléfono con el número: la persona confirma antes de marcar.
@Composable
internal fun BotonesEmergenciaViaje(modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    var elegirContacto by remember { mutableStateOf(false) }
    var editarContacto by remember { mutableStateOf(false) }
    // Cada número que se puede marcar, con el texto de su botón.
    val llamadas = ContactosEmergenciaStore.llamables.flatMap { contacto ->
        val numero = contacto.numero ?: return@flatMap emptyList()
        listOfNotNull(
            L.t("Llamar a ", "Call ") + contacto.nombreVisible to numero,
            contacto.alternativo?.let { L.t("Llamar a ", "Call ") + contacto.nombreVisible + L.t(" (otro número)", " (other number)") to it }
        )
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Compartir la ubicación del viaje, en vivo o un punto fijo (e9de001 de iOS).
        BotonCompartirUbicacion()
        CirculoLlamada(Icons.Filled.Phone, Color.White, Color(0xFFFF3B30),
            L.t("Llamar al 105, emergencias", "Call 105, emergency services"),
            L.t("Abre la app Teléfono para llamar a la Policía", "Opens the Phone app to call the police")) {
            AppHaptics.impacto()
            marcarTelefono(contexto, "105")
        }
        CirculoLlamada(Icons.Filled.Person, AcentoInterfaz, AppSurface,
            if (llamadas.isEmpty()) L.t("Añadir contacto de emergencia", "Add emergency contact")
            else L.t("Llamar a mi contacto de emergencia", "Call my emergency contact"),
            if (llamadas.size == 1) ContactosEmergenciaStore.llamables.firstOrNull()?.nombreVisible.orEmpty() else "") {
            AppHaptics.impacto()
            when (llamadas.size) {
                0 -> editarContacto = true
                1 -> marcarTelefono(contexto, llamadas[0].second)
                else -> elegirContacto = true
            }
        }
    }
    if (elegirContacto) AlertDialog(onDismissRequest = { elegirContacto = false },
        title = { Text(L.t("Llamar a un contacto", "Call a contact")) },
        text = {
            Column {
                llamadas.forEach { (titulo, numero) ->
                    TextButton(onClick = { elegirContacto = false; marcarTelefono(contexto, numero) }, modifier = Modifier.fillMaxWidth()) { Text(titulo) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { elegirContacto = false }) { Text(L.t("Cancelar", "Cancel")) } })
    if (editarContacto) ContactoEmergenciaSheet(0) { editarContacto = false }
}

@Composable
private fun CirculoLlamada(icono: androidx.compose.ui.graphics.vector.ImageVector, tinta: Color, fondo: Color,
    etiqueta: String, pista: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(fondo)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = etiqueta; if (pista.isNotEmpty()) stateDescription = pista },
        contentAlignment = Alignment.Center
    ) {
        Icon(icono, null, tint = tinta, modifier = Modifier.size(22.dp))
    }
}
