package com.example.rutautpnative.ui.screens

import com.example.rutautpnative.ui.components.recordarFocoDeTitulo
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.data.monedero.*
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QRPasajeSheet(onDismiss: () -> Unit) {
    var billetera by remember { mutableStateOf(PagoQR.Billetera.YAPO) }
    var escanear by remember { mutableStateOf(false) }
    val invalido by MonederoStore.datosLocalesInvalidos.collectAsState()
    val qr: Bitmap? = null
    LaunchedEffect(Unit) { MonederoStore.reintentarLectura() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AppBackground) {
        FormularioPagoQR(billetera, { billetera = it }, qr, invalido, { escanear = true }, MonederoStore::reintentarLectura, onDismiss)
    }
    if (escanear) EscanerQRScreen { escanear = false }
}

@Composable
internal fun FormularioPagoQR(billetera: PagoQR.Billetera, onBilletera: (PagoQR.Billetera) -> Unit, qr: Bitmap?, invalido: Boolean,
    onEscanear: () -> Unit, onReintentar: () -> Unit, onCerrar: () -> Unit) {
    val cuenta = PagoQR.cuentaDemo.copy(billetera = billetera)
    Column(Modifier.fillMaxWidth()) {
        CabeceraMonedero(L.t("Pagar con QR", "Pay with QR"), L.t("Listo", "Done"), onCerrar)
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            if (invalido) AvisoMonederoInvalido(onReintentar)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(L.t("PAGAR", "PAY"), style = BodyXsMedium, color = OnSurfaceVariant)
                Button(onClick = onEscanear, enabled = !invalido, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = OnSurface, contentColor = AppBackground)) { Icon(Icons.Filled.QrCodeScanner, null); Spacer(Modifier.width(10.dp)); Text(L.t("Escanear un QR", "Scan a QR"), style = BodyMdMedium) }
                Text(L.f("Escanea el QR del cobrador y se descuenta el pasaje ({0}) del saldo de demostración.", "Scan the collector's QR and the fare ({0}) is deducted from the demo balance.", MonederoStore.tarifaTexto), style = BodyXs, color = OnSurfaceVariant)
            }
            Text(L.t("Operación simulada, sin dinero real.", "Simulated operation, no real money."), style = BodyXs, color = OnSurfaceVariant)
        }
    }
}

@Composable
private fun CabeceraMonedero(titulo: String, accion: String, onCerrar: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(titulo, style = HeadlineSm, color = OnSurface, modifier = Modifier.weight(1f).then(recordarFocoDeTitulo(titulo)))
        TextButton(onClick = onCerrar) { Text(accion, style = BodyMdMedium) }
    }
}

@Composable
private fun GrupoFormularioMonedero(titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(titulo, style = BodyXsMedium, color = OnSurfaceVariant, modifier = Modifier.semantics { heading() })
        Surface(shape = RoundedCornerShape(18.dp), color = SuperficieAgrupada) { Column(Modifier.fillMaxWidth(), content = contenido) }
    }
}

@Composable
private fun MarcaMonedero(billetera: PagoQR.Billetera) {
    Surface(shape = RoundedCornerShape(10.dp), color = billetera.colorMarca) { Text(billetera.nombreMarca, style = HeadlineSm, color = billetera.colorTextoMarca, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
}

@Composable
private fun DatoCuentaMonedero(titulo: String, valor: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) { Text(titulo, style = BodySm, color = OnSurfaceVariant); Text(valor, style = BodySm, color = OnSurface, modifier = Modifier.weight(1f), textAlign = TextAlign.End) }
}

@Composable
private fun AvisoMonederoInvalido(onReintentar: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(L.t("No se pudieron recuperar los datos del monedero. Las operaciones están bloqueadas y los datos originales se conservan.", "Wallet data could not be recovered. Operations are blocked and the original data has been preserved."), style = BodySm, color = AppError); OutlinedButton(onClick = onReintentar) { Text(L.t("Reintentar lectura", "Retry reading")) } }
}
