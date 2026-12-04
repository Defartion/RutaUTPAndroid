package com.example.rutautpnative.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rutautpnative.data.monedero.MonederoStore
import com.example.rutautpnative.data.monedero.MovimientoMonedero
import com.example.rutautpnative.data.monedero.PagoQR
import com.example.rutautpnative.data.tarjetas.TarjetasStore
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

//----Hojas del monedero (puerto del MonederoView.swift + MetodosPagoSheet)----
// Todo es DEMO: no se procesa ningun pago real, no se abre ninguna app de
// pagos y el saldo vive solo en este dispositivo (textos honestos del iOS).

private fun descripcionMovimiento(m: MovimientoMonedero): String =
    if (m.esRecarga) L.t("Recarga de demostración", "Demo top-up")
    else L.t("Pasaje (simulado)", "Fare (simulated)")

private fun fechaMovimiento(m: MovimientoMonedero): String =
    SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date((m.fecha * 1000).toLong()))

//----MonederoCard (MonederoCard.swift de iOS)----
// Tarjeta clara con el saldo de demostración, botón para ocultarlo, su
// equivalencia en pasajes y los botones Recargar y Pagar con QR.
private const val CLAVE_SALDO_OCULTO = "perfil.monedero.saldoOculto.v1"

@Composable
fun MonederoCard(onRecargar: () -> Unit, onPagarQR: () -> Unit, empresa: TematicaEmpresa = TematicaEmpresaStore.seleccion) {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { contexto.getSharedPreferences("rutautp.persistencia", android.content.Context.MODE_PRIVATE) }
    var saldoOculto by remember { mutableStateOf(prefs.getBoolean(CLAVE_SALDO_OCULTO, false)) }
    val saldo by MonederoStore.saldoCentimos.collectAsState()
    val invalido by MonederoStore.datosLocalesInvalidos.collectAsState()
    val saldoTexto = if (invalido) "S/ —" else "S/ %.2f".format(saldo / 100.0)
    val pasajes = (saldo / MonederoStore.TARIFA_CENTIMOS).toInt()
    val resumen = if (saldoOculto) L.t("Saldo oculto", "Balance hidden")
        else L.f("Saldo de demostración {0}, aproximadamente {1} pasajes a {2}", "Demo balance {0}, approximately {1} fares at {2}",
            saldoTexto, pasajes.toString(), MonederoStore.tarifaTexto)
    val textoGrande = LocalDensity.current.fontScale >= 1.5f

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SuperficieAgrupada)
            .semantics { contentDescription = L.t("Monedero ", "Wallet ") + empresa.nombre }
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.ConfirmationNumber, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
            Text(L.t("Saldo de demostración", "Demo balance"), style = BodySmMedium, color = OnSurfaceVariant, modifier = Modifier.weight(1f))
            IconButton(onClick = {
                com.example.rutautpnative.ui.components.AppHaptics.seleccion()
                saldoOculto = !saldoOculto
                prefs.edit().putBoolean(CLAVE_SALDO_OCULTO, saldoOculto).apply()
            }, modifier = Modifier.size(44.dp)) {
                Icon(if (saldoOculto) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    if (saldoOculto) L.t("Mostrar saldo", "Show balance") else L.t("Ocultar saldo", "Hide balance"), tint = AcentoInterfaz)
            }
        }
        Column(Modifier.clearAndSetSemantics { contentDescription = L.t("Saldo de demostración", "Demo balance"); stateDescription = resumen },
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (saldoOculto) "••••" else saldoTexto, maxLines = 1, color = OnSurface,
                style = TextStyle(fontSize = 34.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"))
            Text(if (saldoOculto) L.t("Saldo oculto", "Balance hidden")
                else L.f("≈ {0} pasajes a {1}", "≈ {0} fares at {1}", pasajes.toString(), MonederoStore.tarifaTexto),
                style = BodySm, color = OnSurfaceVariant)
        }
        val recargar: @Composable (Modifier) -> Unit = { m ->
            BotonMonedero(L.t("Recargar", "Top up"), Icons.Filled.Add, destacado = false, habilitado = !invalido, modifier = m, accion = onRecargar)
        }
        val pagar: @Composable (Modifier) -> Unit = { m ->
            BotonMonedero(L.t("Pagar con QR", "Pay with QR"), Icons.Filled.QrCodeScanner, destacado = true, habilitado = !invalido, modifier = m, accion = onPagarQR)
        }
        if (textoGrande) Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            recargar(Modifier.fillMaxWidth()); pagar(Modifier.fillMaxWidth())
        } else Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            recargar(Modifier.weight(1f)); pagar(Modifier.weight(1f))
        }
    }
}

/** Botón del monedero: «Pagar con QR» va destacado con el color del texto. */
@Composable
private fun BotonMonedero(titulo: String, icono: androidx.compose.ui.graphics.vector.ImageVector, destacado: Boolean, habilitado: Boolean,
    modifier: Modifier, accion: () -> Unit) {
    val fondo = if (destacado) OnSurface else SurfaceContainerHigh
    val tinta = if (destacado) AppBackground else OnSurface
    Row(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).background(if (habilitado) fondo else fondo.copy(alpha = .4f))
            .clickable(enabled = habilitado, role = androidx.compose.ui.semantics.Role.Button) {
                com.example.rutautpnative.ui.components.AppHaptics.impacto(); accion()
            }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        Icon(icono, null, tint = tinta, modifier = Modifier.size(18.dp))
        Text(titulo, style = BodySmMedium, color = tinta)
    }
}

//----Mis tarjetas (MetodosPagoSheet de iOS)----
// Referencias con nombre, red y últimos 4 dígitos. Nunca guarda el número
// completo ni el CVV, y no permite pagar.
@Composable
fun MetodosPagoSheet(onDismiss: () -> Unit) {
    val tarjetas by TarjetasStore.tarjetas.collectAsState()
    var mostrarForm by remember { mutableStateOf(false) }
    var detalleId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val detalle = detalleId?.let { id -> tarjetas.firstOrNull { it.id == id } }
    val noGuardado = L.t("No se pudo guardar el cambio. Tus tarjetas anteriores se conservan.", "Couldn't save the change. Your previous cards are preserved.")

    if (detalle != null) DetalleTarjeta(detalle, esPrincipal = tarjetas.firstOrNull()?.id == detalle.id,
        onVolver = { detalleId = null },
        onPrincipal = { if (!TarjetasStore.hacerPrincipalConResultado(detalle.id)) error = noGuardado },
        onEliminar = { if (TarjetasStore.eliminar(detalle.id)) detalleId = null else error = noGuardado })
    else com.example.rutautpnative.ui.components.HojaMenu(L.t("Mis tarjetas", "My cards"), onDismiss, textoCerrar = L.t("Listo", "Done")) {
        com.example.rutautpnative.ui.components.SeccionMenu {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.CreditCard, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
                    Text(L.t("Referencias de tarjetas", "Card references"), style = HeadlineXs, color = OnSurface)
                }
                Text(L.t("Organiza tus tarjetas con un nombre, su red y los últimos cuatro dígitos. Estas referencias se guardan en el llavero de este dispositivo. No permiten pagar, recargar el monedero ni usar NFC.",
                    "Organize your cards using a name, their network and the last four digits. These references are saved in this device's Keychain. They cannot be used to pay, top up the wallet or use NFC."),
                    style = BodyXs, color = OnSurfaceVariant)
            }
        }
        com.example.rutautpnative.ui.components.SeccionMenu(pie = L.t("Son referencias guardadas en este dispositivo. No habilitan pagos ni verifican la tarjeta con el banco.",
            "These are references saved on this device. They don't enable payments or verify cards with the bank.")) {
            if (tarjetas.isEmpty()) Column(Modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.CreditCard, null, tint = OnSurfaceVariant, modifier = Modifier.size(36.dp))
                Text(L.t("Sin referencias guardadas", "No saved references"), style = HeadlineXs, color = OnSurface)
                Text(L.t("Añade una referencia para identificar tus tarjetas aquí.", "Add a reference to identify your cards here."),
                    style = BodySm, color = OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            tarjetas.forEachIndexed { i, tarjeta ->
                if (i > 0 || tarjetas.isEmpty()) com.example.rutautpnative.ui.components.DivisorSeccion(52)
                Row(Modifier.fillMaxWidth().clickable(role = androidx.compose.ui.semantics.Role.Button) { detalleId = tarjeta.id }
                    .padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.CreditCard, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tarjeta.etiqueta, style = HeadlineXs, color = OnSurface)
                        Text(tarjeta.nombre, style = BodySm, color = OnSurfaceVariant)
                        if (i == 0) Text(L.t("Principal", "Default"), style = BodyXsMedium, color = AcentoInterfaz)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant.copy(alpha = .55f), modifier = Modifier.size(18.dp))
                }
            }
            com.example.rutautpnative.ui.components.DivisorSeccion(52)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = androidx.compose.ui.semantics.Role.Button) { mostrarForm = true }
                .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.AddCircle, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
                Text(L.t("Añadir referencia", "Add reference"), style = BodyMd, color = AcentoInterfaz)
            }
        }
    }
    if (mostrarForm) TarjetaFormSheet(onGuardar = { nombre, red, ultimos4 ->
        if (TarjetasStore.agregar(nombre, red, ultimos4)) { mostrarForm = false; true }
        else { error = L.t("La referencia no es válida o ya está guardada.", "The reference is invalid or already saved.").takeIf { nombre.isBlank() || ultimos4.length != 4 } ?: noGuardado; false }
    }, onCancelar = { mostrarForm = false })
    error?.let { mensaje -> AlertDialog(onDismissRequest = { error = null },
        title = { Text(L.t("No se pudo guardar", "Couldn't save")) }, text = { Text(mensaje) },
        confirmButton = { TextButton(onClick = { error = null }) { Text(L.t("Aceptar", "OK")) } }) }
}

/** Detalle de una referencia: datos, elegir como principal y eliminar. */
@Composable
private fun DetalleTarjeta(tarjeta: TarjetasStore.TarjetaGuardada, esPrincipal: Boolean, onVolver: () -> Unit,
    onPrincipal: () -> Unit, onEliminar: () -> Unit) {
    var confirmar by remember { mutableStateOf(false) }
    com.example.rutautpnative.ui.components.HojaMenu(tarjeta.etiqueta, onVolver, textoCerrar = L.t("Volver", "Back")) {
        com.example.rutautpnative.ui.components.SeccionMenu {
            FilaConstancia(L.t("Nombre", "Name"), tarjeta.nombre)
            com.example.rutautpnative.ui.components.DivisorSeccion()
            FilaConstancia(L.t("Red", "Network"), tarjeta.red)
            com.example.rutautpnative.ui.components.DivisorSeccion()
            FilaConstancia(L.t("Últimos 4 dígitos", "Last 4 digits"), "•••• ${tarjeta.ultimos4}")
        }
        com.example.rutautpnative.ui.components.SeccionMenu {
            if (esPrincipal) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.CheckCircle, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
                Text(L.t("Referencia principal", "Primary reference"), style = BodyMd, color = OnSurface)
            } else TextButton(onClick = onPrincipal, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(L.t("Elegir como principal", "Set as default"), color = AcentoInterfaz, modifier = Modifier.fillMaxWidth())
            }
            com.example.rutautpnative.ui.components.DivisorSeccion()
            TextButton(onClick = { confirmar = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(L.t("Eliminar referencia", "Delete reference"), color = AppError, modifier = Modifier.fillMaxWidth())
            }
        }
    }
    if (confirmar) AlertDialog(onDismissRequest = { confirmar = false },
        title = { Text(L.t("¿Eliminar esta referencia?", "Delete this reference?")) },
        text = { Text(L.t("Solo se eliminará la referencia local; tu tarjeta bancaria no se modifica.", "Only the local reference will be removed; your bank card will not change.")) },
        confirmButton = { TextButton(onClick = { confirmar = false; onEliminar() }) { Text(L.t("Eliminar", "Delete"), color = AppError) } },
        dismissButton = { TextButton(onClick = { confirmar = false }) { Text(L.t("Cancelar", "Cancel")) } })
}
