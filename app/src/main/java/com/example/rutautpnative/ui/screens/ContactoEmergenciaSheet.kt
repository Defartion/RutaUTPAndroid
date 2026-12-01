package com.example.rutautpnative.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.data.*
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*

/** Editor de un contacto de emergencia. [ranura] 0 es el principal; 1 y 2, los
 *  adicionales (ContactoEmergenciaSheet(ranura:) de iOS beacb63). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactoEmergenciaSheet(ranura: Int = 0, onCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val store = ContactosEmergenciaStore
    val ranuraValida = ranura.coerceIn(0, ContactosEmergenciaStore.MAXIMO - 1)
    val guardados = remember(ranuraValida) { store.campos(ranuraValida) }
    var nombre by remember { mutableStateOf(guardados.nombre) }
    var parentesco by remember { mutableStateOf(guardados.parentesco) }
    var numero by remember { mutableStateOf(guardados.numero) }
    var alternativo by remember { mutableStateOf(guardados.alternativo) }
    var confirmarEliminar by remember { mutableStateOf(false) }
    val telefono = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.data?.let { uri -> runCatching {
            ctx.contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    // Un contacto nuevo de la agenda reemplaza todo el formulario (f3e15a8 de iOS).
                    nombre = cursor.getString(0).orEmpty().trim().take(120)
                    parentesco = ""
                    alternativo = ""
                    numero = ContactoEmergencia.numeroDeAgenda(cursor.getString(1).orEmpty())
                }
            }
        } }
    }
    val principal = ContactoEmergencia.telefonoValido(numero)
    val segundo = ContactoEmergencia.telefonoValido(alternativo)
    val puedeGuardar = nombre.isNotBlank() && principal != null && (alternativo.isBlank() || (segundo != null && segundo != principal))
    ModalBottomSheet(onDismissRequest = onCerrar, containerColor = AppSurface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(L.t("Contacto de emergencia", "Emergency contact"), style = HeadlineMd)
            OutlinedButton(onClick = { runCatching { telefono.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) } }) { Text(L.t("Elegir de contactos", "Choose from contacts")) }
            OutlinedTextField(nombre, { nombre = it.take(120) }, label = { Text(L.t("Nombre", "Name")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            // Un contacto de la agenda sin nombre deja el botón desactivado: se explica qué falta.
            if (nombre.isBlank() && principal != null) Text(L.t("Escribe un nombre para guardar el contacto.", "Enter a name to save the contact."), style = BodyXs, color = AppError)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Parentesco.entries.forEach { valor -> FilterChip(parentesco == valor.clave, { parentesco = valor.clave }, label = { Text(valor.label) }) }
            }
            OutlinedTextField(numero, { numero = it.take(40) }, label = { Text(L.t("Número principal", "Primary phone")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(alternativo, { alternativo = it.take(40) }, label = { Text(L.t("Número alternativo (opcional)", "Alternative phone (optional)")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Text(L.t("Usa entre 7 y 15 dígitos, con código de país si hace falta. El número alternativo debe ser diferente.", "Use 7 to 15 digits, with country code if needed. The alternative number must be different."), style = BodyXs)
            Button(onClick = {
                store.guardar(ranuraValida, ContactosEmergenciaStore.Campos(nombre.trim(), parentesco, principal!!, segundo.orEmpty()))
                onCerrar()
            }, enabled = puedeGuardar, modifier = Modifier.fillMaxWidth()) { Text(L.t("Guardar", "Save")) }
            if (store.ocupada(ranuraValida)) TextButton(onClick = { confirmarEliminar = true }) { Text(L.t("Eliminar contacto", "Delete contact"), color = AppError) }
            Text(L.t("El mismo contacto en Perfil, Seguridad y durante el viaje", "The same contact in Profile, Safety and during your trip"), style = BodyXs, color = OnSurfaceVariant)
            Text(L.t("Se guarda solo en este teléfono. Las llamadas se abren en la aplicación de teléfono.", "Stored only on this phone. Calls open in the phone app."), style = BodyXs)
            TextButton(onClick = onCerrar) { Text(L.t("Cancelar", "Cancel")) }
        }
    }
    if (confirmarEliminar) AlertDialog(onDismissRequest = { confirmarEliminar = false },
        title = { Text(L.t("¿Eliminar contacto?", "Delete contact?")) },
        text = { Text(L.t("Se quitará de Perfil, Seguridad y del viaje.", "It will be removed from Profile, Safety and your trip.")) },
        // Sube los contactos siguientes para no dejar huecos.
        confirmButton = { TextButton(onClick = { store.quitar(ranuraValida); onCerrar() }) { Text(L.t("Eliminar", "Delete")) } },
        dismissButton = { TextButton(onClick = { confirmarEliminar = false }) { Text(L.t("Cancelar", "Cancel")) } })
}

/** Contactos guardados, cada uno abre su editor, y «Añadir otro contacto»
 *  mientras quede una ranura libre (Datos personales de iOS beacb63). */
@Composable
fun ContactoEmergenciaCard(onEditar: (Int) -> Unit) {
    val lista = ContactosEmergenciaStore.lista
    val libre = ContactosEmergenciaStore.siguienteRanuraLibre()
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(L.t("Contactos de emergencia", "Emergency contacts"), style = HeadlineSm)
            lista.forEach { contacto ->
                val detalle = listOfNotNull(contacto.relacion, contacto.numeroGuardado.ifEmpty { null }).joinToString(" · ")
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = L.t("Editar contacto", "Edit contact")) { onEditar(contacto.ranura) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.AccountCircle, null, tint = AcentoInterfaz)
                    Column(Modifier.weight(1f)) {
                        Text(contacto.nombreVisible, style = BodyMd, color = OnSurface)
                        if (detalle.isNotEmpty()) Text(detalle, style = BodyXs, color = OnSurfaceVariant)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant)
                }
            }
            libre?.let { ranura ->
                TextButton(onClick = { onEditar(ranura) }) {
                    Icon(Icons.Filled.PersonAdd, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (lista.isEmpty()) L.t("Añadir contacto", "Add contact") else L.t("Añadir otro contacto", "Add another contact"))
                }
            }
            Text(L.t("Hasta 3 contactos. Los mismos en Perfil, Seguridad y durante el viaje.", "Up to 3 contacts. The same in Profile, Safety and during your trip."),
                style = BodyXs, color = OnSurfaceVariant)
        }
    }
}

/** Abre la app Teléfono con el número: la persona confirma antes de llamar. */
internal fun marcarTelefono(contexto: android.content.Context, numero: String) {
    runCatching { contexto.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$numero"))) }
}
