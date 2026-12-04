package com.example.rutautpnative.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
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

/** Editor de un contacto de emergencia (ContactoEmergenciaSheet de iOS). [ranura]
 *  0 es el principal; 1 y 2, los adicionales. Un solo editor para Datos
 *  personales, Seguridad y el viaje. */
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
    var menuParentesco by remember { mutableStateOf(false) }
    val textoGrande = LocalDensity.current.fontScale >= 1.5f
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
    val nombreLimpio = nombre.trim()
    val principal = ContactoEmergencia.telefonoValido(numero)
    val errorAlternativo = alternativo.trim().takeIf { it.isNotEmpty() }?.let {
        val otro = ContactoEmergencia.telefonoValido(alternativo)
        when {
            otro == null -> L.t("Usa entre 7 y 15 dígitos, con código de país si hace falta.", "Use 7 to 15 digits, with a country code if needed.")
            otro == principal -> L.t("Usa un número diferente al principal.", "Use a different number from the primary one.")
            else -> null
        }
    }
    val puedeGuardar = nombreLimpio.isNotEmpty() && principal != null && errorAlternativo == null
    val hayContacto = listOf(guardados.nombre, guardados.numero, guardados.alternativo, guardados.parentesco).any { it.isNotEmpty() }
    val relacion = Parentesco.desdeClave(parentesco) ?: parentesco.ifEmpty { L.t("Sin especificar", "Not specified") }
    val colores = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)

    ModalBottomSheet(onDismissRequest = onCerrar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AppBackground) {
        Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Text(L.t("Mi contacto", "My contact"), style = HeadlineXs, color = OnSurface,
                modifier = Modifier.semantics { heading() }.then(com.example.rutautpnative.ui.components.recordarFocoDeTitulo("contacto$ranuraValida")))
            TextButton(onClick = onCerrar, modifier = Modifier.align(Alignment.CenterStart)) {
                Text(L.t("Cancelar", "Cancel"), style = BodyMdMedium, color = AcentoInterfaz)
            }
        }
        Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            // Vista previa: iniciales o persona, nombre y parentesco.
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val avatar: @Composable () -> Unit = {
                    Box(Modifier.size(56.dp).clip(CircleShape).background(SurfaceContainerHigh).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
                        if (nombreLimpio.isEmpty()) Icon(Icons.Filled.Person, null, tint = AcentoInterfaz, modifier = Modifier.size(26.dp))
                        else Text(nombreLimpio.split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull() }.joinToString("").uppercase(), style = HeadlineSm, color = AcentoInterfaz, maxLines = 1)
                    }
                }
                val datos: @Composable () -> Unit = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(nombreLimpio.ifEmpty { L.t("Mi contacto", "My contact") }, style = HeadlineSm, color = OnSurface)
                        if (parentesco.isNotEmpty()) Text(relacion, style = BodySm, color = OnSurfaceVariant)
                    }
                }
                if (textoGrande) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { avatar(); datos() }
                else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) { avatar(); datos() }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Link, null, tint = OnSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text(L.t("El mismo contacto en Perfil, Seguridad y durante el viaje", "The same contact in Profile, Safety and during your trip"),
                        style = BodyXs, color = OnSurfaceVariant)
                }
            }
            // Elegir de Contactos
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp)).background(SuperficieAgrupada)
                .clickable(role = Role.Button) { runCatching { telefono.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) } }
                .padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Contacts, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
                Text(L.t("Elegir de Contactos", "Choose from Contacts"), style = BodyMd, color = AcentoInterfaz, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ChevronRight, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
            }
            // Formulario
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SuperficieAgrupada)) {
                CampoContacto(L.t("Nombre", "Name"), nombre, { nombre = it.take(120) }, L.t("Nombre y apellido", "Full name"),
                    L.t("Nombre del contacto", "Contact name"), KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next), colores)
                // Un contacto de la agenda sin nombre deja el botón desactivado: se explica qué falta.
                if (nombreLimpio.isEmpty() && principal != null) ErrorCampo(L.t("Escribe un nombre para guardar el contacto.", "Enter a name to save the contact."))
                HorizontalDivider(Modifier.padding(start = 16.dp), color = OutlineVariant.copy(alpha = .4f))
                Box {
                    Column(Modifier.fillMaxWidth().clickable(role = Role.DropdownList) { menuParentesco = true }
                        .clearAndSetSemantics { contentDescription = L.t("Parentesco del contacto", "Relationship of the contact") + ": " + relacion; role = Role.DropdownList }
                        .padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(L.t("Parentesco", "Relationship"), style = BodyXs, color = OnSurfaceVariant)
                        Row(Modifier.heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(relacion, style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                            Icon(Icons.Filled.UnfoldMore, null, tint = AcentoInterfaz, modifier = Modifier.size(18.dp))
                        }
                    }
                    DropdownMenu(expanded = menuParentesco, onDismissRequest = { menuParentesco = false }) {
                        DropdownMenuItem(text = { Text(L.t("Sin especificar", "Not specified")) }, onClick = { parentesco = ""; menuParentesco = false },
                            trailingIcon = { if (parentesco.isEmpty()) Icon(Icons.Filled.Check, null, tint = AcentoInterfaz) })
                        Parentesco.entries.forEach { opcion ->
                            DropdownMenuItem(text = { Text(opcion.label) }, onClick = { parentesco = opcion.clave; menuParentesco = false },
                                trailingIcon = { if (parentesco == opcion.clave) Icon(Icons.Filled.Check, null, tint = AcentoInterfaz) })
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(start = 16.dp), color = OutlineVariant.copy(alpha = .4f))
                CampoContacto(L.t("Teléfono principal", "Primary phone"), numero, { numero = it.take(40) }, L.t("Ej. +51 999 888 777", "E.g. +51 999 888 777"),
                    L.t("Teléfono principal", "Primary phone"), KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next), colores)
                if (numero.isNotBlank() && principal == null) ErrorCampo(L.t("Usa entre 7 y 15 dígitos, con código de país si hace falta.", "Use 7 to 15 digits, with a country code if needed."))
                HorizontalDivider(Modifier.padding(start = 16.dp), color = OutlineVariant.copy(alpha = .4f))
                CampoContacto(L.t("Teléfono alternativo (opcional)", "Alternate phone (optional)"), alternativo, { alternativo = it.take(40) },
                    L.t("Ej. +51 999 888 777", "E.g. +51 999 888 777"), L.t("Teléfono alternativo (opcional)", "Alternate phone (optional)"),
                    KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done), colores)
                errorAlternativo?.let { ErrorCampo(it) }
            }
            if (hayContacto) TextButton(onClick = { confirmarEliminar = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Filled.PersonRemove, null, tint = AppError, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(L.t("Quitar contacto", "Remove contact"), style = BodyMd, color = AppError)
            }
        }
        // Guardar, siempre visible abajo.
        Box(Modifier.fillMaxWidth().background(AppSurface).navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(if (puedeGuardar) PrimaryFill else SurfaceContainerHigh)
                .clickable(enabled = puedeGuardar, role = Role.Button) {
                    store.guardar(ranuraValida, ContactosEmergenciaStore.Campos(nombreLimpio, parentesco, principal ?: return@clickable,
                        ContactoEmergencia.telefonoValido(alternativo).orEmpty()))
                    com.example.rutautpnative.ui.components.AppHaptics.exito()
                    onCerrar()
                }, contentAlignment = Alignment.Center) {
                Text(L.t("Guardar contacto", "Save contact"), style = BodyMdMedium, color = if (puedeGuardar) OnPrimaryFill else OnSurfaceVariant)
            }
        }
    }
    if (confirmarEliminar) AlertDialog(onDismissRequest = { confirmarEliminar = false },
        title = { Text(L.t("¿Quitar contacto de emergencia?", "Remove emergency contact?")) },
        text = { Text(L.t("Se quitará de Perfil, Seguridad y del viaje.", "It will be removed from Profile, Safety and your trip.")) },
        // Sube los contactos siguientes para no dejar huecos.
        confirmButton = { TextButton(onClick = { store.quitar(ranuraValida); onCerrar() }) { Text(L.t("Quitar contacto", "Remove contact"), color = AppError) } },
        dismissButton = { TextButton(onClick = { confirmarEliminar = false }) { Text(L.t("Cancelar", "Cancel")) } })
}

@Composable
private fun CampoContacto(titulo: String, valor: String, onCambio: (String) -> Unit, ejemplo: String, lectura: String,
    teclado: KeyboardOptions, colores: TextFieldColors) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(titulo, style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
        TextField(valor, onCambio, singleLine = true, placeholder = { Text(ejemplo) }, keyboardOptions = teclado, colors = colores,
            textStyle = BodyMd, modifier = Modifier.fillMaxWidth().semantics { contentDescription = lectura })
    }
}

@Composable
private fun ErrorCampo(texto: String) {
    Text(texto, style = BodyXs, color = AppError, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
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
