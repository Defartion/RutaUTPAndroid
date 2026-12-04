package com.example.rutautpnative.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.rutautpnative.data.imagenes.ProfileImageStore
import com.example.rutautpnative.ui.components.*
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

//----Carné Digital de muestra (CarneDigitalView de iOS)----
// Tarjeta con foto, código ficticio y código de barras, aviso de muestra y la
// marca de la institución. No valida nada: lo dice dentro de la tarjeta.
@Composable
fun CarneDigitalScreen(nombre: String, empresa: TematicaEmpresa, onCerrar: () -> Unit) {
    val contexto = LocalContext.current
    val esUTP = empresa == TematicaEmpresa.UTP
    val codigo = if (esUTP) "1234567" else "DEMO-${empresa.id.uppercase()}"
    val foto by produceState<Bitmap?>(null, ProfileImageStore.revision) { value = ProfileImageStore.cargar(contexto) }
    val barras by produceState<Bitmap?>(null, codigo) { value = withContext(Dispatchers.Default) { CodigoBarras.code128(codigo, 1000, 240) } }
    var encuadre by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf(false) }
    var fuente by remember { mutableStateOf(false) }
    val selector = rememberSelectorFoto(L.t("Foto de perfil", "Profile photo")) { if (it != null) encuadre = it }
    val mostaza = Color(0xFFDBA612)
    val onMostaza = Color(0xFF4A3700)
    val gris = Color.Gray.copy(alpha = .45f)
    Dialog(onDismissRequest = onCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = AppSurface) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)) {
                // Encabezado
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(AppPrimary.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.AccountBox, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(L.t("Carné Digital · muestra", "Digital ID · sample"), style = HeadlineMd, color = OnSurface)
                            if (!esUTP) Text(empresa.nombre, style = BodySm, color = OnSurfaceVariant)
                        }
                    }
                    IconButton(onClick = onCerrar) { Icon(Icons.Filled.Close, L.t("Cerrar", "Close"), tint = OnSurface) }
                }
                // Carné
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SurfaceContainerLowest)
                    .border(0.5.dp, OutlineVariant.copy(alpha = .25f), RoundedCornerShape(18.dp))
                    .semantics { contentDescription = L.t("Carné digital de muestra de ", "Sample digital ID of ") + nombre + ", " + empresa.nombre +
                        L.t(", código ficticio ", ", sample code ") + codigo }) {
                    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 16.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(Modifier.size(88.dp)) {
                            Box(Modifier.size(84.dp).clip(CircleShape).background(PrimaryFill).border(3.dp, Color.White, CircleShape)
                                .clearAndSetSemantics { contentDescription = L.t("Foto de perfil, ", "Profile photo, ") + nombre },
                                contentAlignment = Alignment.Center) {
                                foto?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop) }
                                    ?: Text(nombre.split(" ").filter { it.isNotEmpty() }.take(2).map { it.first() }.joinToString(""), style = HeadlineMd, color = OnPrimaryFill)
                            }
                            Box(Modifier.align(Alignment.BottomEnd).size(32.dp).clip(CircleShape)
                                .clickable(role = Role.Button, onClickLabel = L.t("Doble toque para capturar o elegir tu foto", "Double tap to capture or choose your photo")) {
                                    AppHaptics.impacto(); fuente = true
                                }.semantics { contentDescription = L.t("Cambiar foto del carné", "Change ID photo") }, contentAlignment = Alignment.Center) {
                                Box(Modifier.size(28.dp).clip(CircleShape).background(SurfaceContainerLow).border(1.5.dp, AcentoInterfaz, CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.PhotoCamera, null, tint = AcentoInterfaz, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(nombre, style = HeadlineSm, color = OnSurface)
                            Text(L.t("Identidad no verificada", "Unverified identity"), style = BodyXsMedium, color = OnSurfaceVariant)
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(gris))
                    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(L.t("CÓDIGO DE MUESTRA", "SAMPLE CODE"), style = LabelCapsMd, color = OnSurfaceVariant)
                        Text(codigo, maxLines = 1, color = OnSurface,
                            style = TextStyle(fontSize = if (esUTP) 26.sp else 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = if (esUTP) 3.sp else 1.sp))
                    }
                    Box(Modifier.padding(top = 16.dp).fillMaxWidth().height(1.dp).background(gris))
                    Column(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (esUTP) L.t("Código de demostración. No permite ingresar al campus.", "Demo code. It does not grant campus access.")
                            else L.f("Código de demostración de {0}. No permite acceder a sus instalaciones.", "{0} demo code. It does not grant access to company facilities.", empresa.nombre),
                            style = BodySm, color = OnSurfaceVariant, textAlign = TextAlign.Center)
                        barras?.let {
                            Image(it.asImageBitmap(), L.t("Código de barras de muestra, sin validez: ", "Sample barcode, not valid: ") + codigo,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color.White).padding(10.dp).height(104.dp),
                                contentScale = ContentScale.FillBounds, filterQuality = androidx.compose.ui.graphics.FilterQuality.None)
                        }
                    }
                    // Aviso integrado en la tarjeta, también visible en una captura.
                    Text(if (esUTP) L.t("MUESTRA · SIN VALIDEZ UNIVERSITARIA", "SAMPLE · NOT A VALID UNIVERSITY ID") else L.t("MUESTRA · SIN VALIDEZ CORPORATIVA", "SAMPLE · NOT A VALID COMPANY ID"),
                        style = LabelCapsSm, color = Color.White, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 16.dp).fillMaxWidth().background(Color.Black).padding(vertical = 11.dp))
                }
                // Aviso de demostración
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(mostaza)
                    .clearAndSetSemantics {
                        contentDescription = if (esUTP) L.t("Carné de muestra con código ficticio. No verifica identidad ni matrícula, no está emitido por la universidad y no permite ingresar al campus.",
                            "Sample ID with a fictional code. It does not verify identity or enrollment, is not university-issued and does not grant campus access.")
                        else L.f("Carné de muestra de {0}, con código ficticio. No verifica identidad ni vínculo laboral, no está emitido por la empresa y no permite acceder a sus instalaciones.",
                            "Sample {0} ID with a fictional code. It does not verify identity or employment, is not company-issued and does not grant access to its facilities.", empresa.nombre)
                    }.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("⚠️", style = TextStyle(fontSize = 24.sp))
                    Text(if (esUTP) L.t("Este carné es una muestra con un código ficticio. El nombre y la foto no verifican tu identidad ni tu matrícula. No es una credencial emitida por la universidad y no permite ingresar al campus.",
                            "This ID is a sample with a fictional code. The name and photo do not verify your identity or enrollment. It is not a university-issued credential and does not grant campus access.")
                        else L.f("Este carné es una muestra de {0} con un código ficticio. El nombre y la foto no verifican tu identidad ni tu vínculo laboral. No es una credencial emitida por la empresa y no permite acceder a sus instalaciones.",
                            "This {0} ID is a sample with a fictional code. The name and photo do not verify your identity or employment. It is not a company-issued credential and does not grant access to its facilities.", empresa.nombre),
                        style = BodyXsMedium, color = onMostaza)
                }
                // Marca de la institución
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceContainerLowest)
                    .border(0.5.dp, OutlineVariant.copy(alpha = .3f), RoundedCornerShape(14.dp))
                    .clearAndSetSemantics { contentDescription = if (esUTP) "Universidad Tecnológica del Perú" else empresa.nombre }
                    .padding(vertical = 16.dp, horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (esUTP) Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White).padding(vertical = 10.dp, horizontal = 14.dp)) {
                        com.example.rutautpnative.ui.screens.mapa.LogoEmpresa(empresa, Modifier.widthIn(max = 150.dp).height(40.dp))
                    } else com.example.rutautpnative.ui.screens.mapa.LogoEmpresa(empresa, Modifier.widthIn(max = 180.dp).height(48.dp).padding(vertical = 4.dp))
                    Text(if (esUTP) "UNIVERSIDAD TECNOLÓGICA DEL PERÚ" else empresa.nombre, style = LabelCapsSm, color = OnSurface, textAlign = TextAlign.Center)
                }
            }
        }
    }
    if (fuente) AlertDialog(onDismissRequest = { fuente = false },
        title = { Text(L.t("Foto de perfil", "Profile photo")) },
        text = {
            Column {
                OpcionFoto(Icons.Filled.PhotoCamera, L.t("Tomar foto", "Take photo")) { fuente = false; selector() }
                OpcionFoto(Icons.Filled.PhotoLibrary, L.t("Elegir de la galería", "Choose from photo library")) { fuente = false; selector() }
                if (foto != null) OpcionFoto(Icons.Filled.Crop, L.t("Ajustar foto actual", "Adjust current photo")) { fuente = false; encuadre = foto }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { fuente = false }) { Text(L.t("Cancelar", "Cancel")) } })
    if (error) AlertDialog(onDismissRequest = { error = false },
        title = { Text(L.t("No se pudo guardar la foto", "Couldn't save the photo")) },
        text = { Text(L.t("Comprueba el espacio disponible e inténtalo de nuevo. Tu foto anterior se conserva.", "Check available storage and try again. Your previous photo is preserved.")) },
        confirmButton = { TextButton(onClick = { error = false }) { Text(L.t("Aceptar", "OK")) } })
    encuadre?.let { EditorEncuadre(it, circular = true, onGuardar = { recorte -> error = !ProfileImageStore.guardar(contexto, recorte); encuadre = null }, onCancelar = { encuadre = null }) }
}
