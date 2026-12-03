package com.example.rutautpnative.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.data.ContactoEmergencia
import com.example.rutautpnative.data.ContactosEmergenciaStore
import com.example.rutautpnative.data.PreferenciasPerfilStore
import com.example.rutautpnative.data.imagenes.ProfileImageStore
import com.example.rutautpnative.model.afiliacionPerfil
import com.example.rutautpnative.ui.components.*
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*

//----Datos personales (DatosPersonalesSheet de iOS)----
// Vista de lectura por secciones: cabecera con foto, datos según la empresa,
// datos de contacto y contactos de emergencia. El teléfono y el correo se
// cambian en un editor aparte (EditorDatosPersonales) con validación; cerrar o
// cancelar nunca escribe en las claves del perfil. Se abre desde el menú
// lateral y desde Perfil.

// Datos institucionales (demo, solo lectura, igual que iOS). La identidad de
// muestra es CuentaPerfil; la empresa y la sede salen de la selección
// compartida con el mapa.
private const val CODIGO_UTP = "1234567"
private const val DNI = "76543210"

@Composable
fun DatosPersonalesSheet(onCerrar: () -> Unit) {
    val contexto = LocalContext.current
    val cuenta = com.example.rutautpnative.model.CuentaPerfil.muestra
    val empresa = TematicaEmpresaStore.seleccion
    val correoUTP = if (empresa == TematicaEmpresa.UTP) cuenta.correoUTP else null
    val tituloInstitucion = when (empresa) {
        TematicaEmpresa.UTP -> L.t("Datos académicos", "Academic details")
        TematicaEmpresa.INNOVA_SCHOOLS -> L.t("Datos del colegio", "School details")
        else -> L.t("Datos laborales", "Employment details")
    }
    val tituloSede = when (empresa) {
        TematicaEmpresa.UTP -> L.t("Campus", "Campus")
        TematicaEmpresa.INNOVA_SCHOOLS -> L.t("Sede escolar", "School location")
        else -> L.t("Mi sede de trabajo", "My workplace")
    }
    val nombreSede = com.example.rutautpnative.data.gtfs.TransporteApp.sedeSeleccionada?.takeIf { it.tematica == empresa }?.let {
        if (it.tematica == TematicaEmpresa.UTP) L.t("Campus UTP Trujillo", "UTP Trujillo campus") else it.nombre
    } ?: L.t("Sin sede elegida", "No workplace selected")

    // Foto de perfil persistida (fuente única: ProfileImageStore).
    var fotoPerfil by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(ProfileImageStore.revision) { fotoPerfil = ProfileImageStore.cargar(contexto) }
    var bitmapParaEncuadre by remember { mutableStateOf<Bitmap?>(null) }
    val abrirSelectorFoto = rememberSelectorFoto(titulo = L.t("Foto de perfil", "Profile photo")) { bitmapParaEncuadre = it }
    var mostrarFuenteFoto by remember { mutableStateOf(false) }
    var editandoDatos by remember { mutableStateOf(false) }
    var ranuraEmergencia by remember { mutableStateOf<Int?>(null) }
    val textoGrande = LocalDensity.current.fontScale >= 1.5f

    HojaMenu(L.t("Datos personales", "Personal details"), onCerrar) {
        // Cabecera: foto (cambiar), logo de la empresa, nombre y afiliación.
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(AcentoInterfaz.copy(alpha = .14f), SuperficieAgrupada)))
            .padding(16.dp)) {
            val foto: @Composable () -> Unit = {
                Box(Modifier.size(76.dp).clip(CircleShape).background(SuperficieAgrupada)
                    .clickable(role = Role.Button) { AppHaptics.impacto(); mostrarFuenteFoto = true }
                    .semantics { contentDescription = L.t("Cambiar foto de perfil", "Change profile photo") },
                    contentAlignment = Alignment.Center) {
                    fotoPerfil?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                        ?: Text(cuenta.iniciales, style = HeadlineMd, color = AcentoInterfaz)
                    Box(Modifier.align(Alignment.BottomEnd).size(24.dp).clip(CircleShape).background(PrimaryFill), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.CameraAlt, null, tint = OnPrimaryFill, modifier = Modifier.size(13.dp))
                    }
                }
            }
            val datos: @Composable () -> Unit = {
                Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.example.rutautpnative.ui.screens.mapa.LogoEmpresa(empresa, Modifier.widthIn(max = 96.dp).height(24.dp))
                    Text(cuenta.nombre, style = HeadlineMd, color = OnSurface)
                    Text(empresa.afiliacionPerfil, style = BodySm, color = OnSurfaceVariant)
                }
            }
            if (textoGrande) Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { foto(); datos() }
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) { foto(); datos() }
        }

        SeccionMenu(cabecera = tituloInstitucion) {
            if (empresa == TematicaEmpresa.UTP) {
                FilaDato(Icons.Outlined.School, L.t("Carrera", "Degree program"), L.t("Ingeniería de Software", "Software Engineering"))
                DivisorSeccion(52)
                FilaDato(Icons.Outlined.Tag, L.t("Código UTP", "UTP code"), CODIGO_UTP)
                DivisorSeccion(52)
                FilaDato(Icons.Outlined.People, L.t("Modalidad", "Study mode"), L.t("Presencial", "In person"))
                DivisorSeccion(52)
            }
            FilaDato(Icons.Outlined.Badge, L.t("DNI", "ID number"), DNI)
            DivisorSeccion(52)
            FilaDato(Icons.Outlined.LocationOn, tituloSede, nombreSede)
        }

        SeccionMenu(cabecera = L.t("Datos de contacto", "Contact details")) {
            FilaDato(Icons.Outlined.Phone, L.t("Teléfono", "Phone"), PreferenciasPerfilStore.telefono)
            DivisorSeccion(52)
            FilaDato(if (correoUTP == null) Icons.Outlined.Email else Icons.Outlined.Lock,
                if (correoUTP == null) L.t("Correo personal", "Personal email") else L.t("Correo UTP de muestra", "Sample UTP email"),
                correoUTP ?: PreferenciasPerfilStore.correoPersonal)
            DivisorSeccion(52)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { AppHaptics.impacto(); editandoDatos = true }
                .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Edit, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
                Text(L.t("Editar datos personales", "Edit personal details"), style = BodyMd, color = AcentoInterfaz)
            }
        }

        val lista = ContactosEmergenciaStore.lista
        SeccionMenu(cabecera = L.t("Contactos de emergencia", "Emergency contacts"),
            pie = L.t("Hasta 3 contactos. Los mismos en Perfil, Seguridad y durante el viaje.", "Up to 3 contacts. The same in Profile, Safety and during your trip.")) {
            lista.forEach { contacto ->
                val detalle = listOfNotNull(contacto.relacion, contacto.numeroGuardado.ifEmpty { null }).joinToString(" · ")
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .clickable(role = Role.Button, onClickLabel = L.t("Editar contacto", "Edit contact")) { AppHaptics.impacto(); ranuraEmergencia = contacto.ranura }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.AccountCircle, null, tint = AcentoInterfaz, modifier = Modifier.size(24.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(contacto.nombreVisible, style = BodyMd, color = OnSurface)
                        if (detalle.isNotEmpty()) Text(detalle, style = BodyXs, color = OnSurfaceVariant)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant.copy(alpha = .6f), modifier = Modifier.size(18.dp))
                }
                DivisorSeccion(52)
            }
            ContactosEmergenciaStore.siguienteRanuraLibre()?.let { libre ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { AppHaptics.impacto(); ranuraEmergencia = libre }
                    .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.PersonAdd, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
                    Text(if (lista.isEmpty()) L.t("Añadir contacto", "Add contact") else L.t("Añadir otro contacto", "Add another contact"),
                        style = BodyMd, color = AcentoInterfaz)
                }
            }
        }
    }

    if (editandoDatos) EditorDatosPersonales(PreferenciasPerfilStore.telefono, PreferenciasPerfilStore.correoPersonal, correoUTP,
        onCancelar = { editandoDatos = false }) { numero, correo ->
        PreferenciasPerfilStore.establecerTelefono(numero)
        correo?.let { PreferenciasPerfilStore.establecerCorreoPersonal(it) }
        editandoDatos = false
    }

    ranuraEmergencia?.let { ranura -> ContactoEmergenciaSheet(ranura) { ranuraEmergencia = null } }

    //----Fuente de la foto (cámara, galería o reencuadrar)----
    if (mostrarFuenteFoto) AlertDialog(
        onDismissRequest = { mostrarFuenteFoto = false },
        title = { Text(L.t("Foto de perfil", "Profile photo")) },
        text = {
            Column {
                OpcionFoto(Icons.Filled.CameraAlt, L.t("Tomar foto", "Take photo")) { mostrarFuenteFoto = false; abrirSelectorFoto() }
                OpcionFoto(Icons.Filled.PhotoLibrary, L.t("Elegir de galería", "Choose from gallery")) { mostrarFuenteFoto = false; abrirSelectorFoto() }
                if (fotoPerfil != null) OpcionFoto(Icons.Filled.Edit, L.t("Ajustar foto actual", "Adjust current photo")) {
                    mostrarFuenteFoto = false; fotoPerfil?.let { bitmapParaEncuadre = it }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { mostrarFuenteFoto = false }) { Text(L.t("Cancelar", "Cancel")) } }
    )

    //----Editor de encuadre circular (perfil)----
    bitmapParaEncuadre?.let { bitmap ->
        EditorEncuadre(bitmap = bitmap, circular = true,
            onGuardar = { recorte -> ProfileImageStore.guardar(contexto, recorte); bitmapParaEncuadre = null },
            onCancelar = { bitmapParaEncuadre = null })
    }
}

/** Dato de solo lectura: icono, título pequeño y valor (fila de iOS). */
@Composable
private fun FilaDato(icono: ImageVector, titulo: String, valor: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icono, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(titulo, style = BodyXs, color = OnSurfaceVariant)
            Text(valor.ifEmpty { L.t("Sin especificar", "Not specified") }, style = BodyMd, color = OnSurface)
        }
    }
}

//----Editor de teléfono y correo (EditorDatosPersonales de iOS)----
// Borrador separado: cancelar o cerrar no guarda nada.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorDatosPersonales(telefonoInicial: String, correoInicial: String, correoUTP: String?,
    onCancelar: () -> Unit, onGuardar: (String, String?) -> Unit) {
    var telefono by remember { mutableStateOf(telefonoInicial) }
    var correo by remember { mutableStateOf(correoInicial) }
    val foco = LocalFocusManager.current
    val numeroValido = ContactoEmergencia.telefonoValido(telefono)
    val telefonoValido = telefono.isBlank() || numeroValido != null
    val correoLimpio = correo.trim()
    val correoValido = correoLimpio.isEmpty() || Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(correoLimpio)
    val puedeGuardar = telefonoValido && (correoUTP != null || correoValido)
    ModalBottomSheet(onDismissRequest = onCancelar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppBackground) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancelar) { Text(L.t("Cancelar", "Cancel"), color = AcentoInterfaz) }
            Text(L.t("Editar datos personales", "Edit personal details"), style = HeadlineXs, color = OnSurface, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).then(recordarFocoDeTitulo()))
            TextButton(onClick = {
                foco.clearFocus()
                onGuardar(numeroValido ?: "", if (correoUTP == null) correoLimpio else null)
                AppHaptics.exito()
            }, enabled = puedeGuardar) { Text(L.t("Guardar", "Save"), style = BodyMdMedium, color = if (puedeGuardar) AcentoInterfaz else OnSurfaceVariant) }
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding()
            .padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            SeccionMenu(cabecera = L.t("Teléfono", "Phone"),
                pie = if (!telefonoValido) L.t("Ingresa un teléfono válido.", "Enter a valid phone number.") else null) {
                CampoEditor(telefono, { telefono = it.take(40) }, L.t("Teléfono", "Phone"), Icons.Outlined.Phone, KeyboardType.Phone, ImeAction.Next, error = !telefonoValido)
            }
            if (correoUTP != null) SeccionMenu(cabecera = L.t("Correo UTP de muestra", "Sample UTP email"),
                pie = L.t("El correo institucional es de solo lectura.", "Your institutional email is read-only.")) {
                FilaDato(Icons.Filled.Lock, L.t("Correo UTP de muestra", "Sample UTP email"), correoUTP)
            } else SeccionMenu(cabecera = L.t("Correo personal", "Personal email"),
                pie = if (!correoValido) L.t("Escribe un correo válido.", "Enter a valid email address.") else null) {
                CampoEditor(correo, { correo = it.take(120) }, L.t("correo@ejemplo.com", "email@example.com"), Icons.Outlined.Email,
                    KeyboardType.Email, ImeAction.Done, error = !correoValido, onListo = { foco.clearFocus() })
            }
            Text(L.t("Estos datos se guardan en este dispositivo.", "These details are saved on this device."), style = BodyXs,
                color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun CampoEditor(valor: String, onCambio: (String) -> Unit, etiqueta: String, icono: ImageVector, teclado: KeyboardType,
    accion: ImeAction, error: Boolean, onListo: () -> Unit = {}) {
    TextField(valor, onCambio, singleLine = true, isError = error,
        placeholder = { Text(etiqueta) }, leadingIcon = { Icon(icono, null, tint = AcentoInterfaz) },
        keyboardOptions = KeyboardOptions(keyboardType = teclado, imeAction = accion, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onDone = { onListo() }),
        colors = TextFieldDefaults.colors(focusedContainerColor = SuperficieAgrupada, unfocusedContainerColor = SuperficieAgrupada,
            errorContainerColor = SuperficieAgrupada),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = etiqueta })
}
