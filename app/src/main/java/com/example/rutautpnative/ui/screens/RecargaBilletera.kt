package com.example.rutautpnative.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.rutautpnative.data.monedero.MonederoStore
import com.example.rutautpnative.data.monedero.MovimientoMonedero
import com.example.rutautpnative.data.monedero.PagoQR
import com.example.rutautpnative.ui.components.AppHaptics
import com.example.rutautpnative.ui.components.DivisorSeccion
import com.example.rutautpnative.ui.components.SeccionMenu
import com.example.rutautpnative.ui.components.recordarFocoDeTitulo
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

//----Recarga con una billetera digital (RecargarSaldoSheet y FlujoRecargaBilletera de iOS)----
// Reproduce los dos flujos con los que las billeteras peruanas se conectan a
// otras apps: Yapo se conecta una vez y luego cobra con un toque; Plun envía
// una solicitud que se confirma en la app del banco y vence a los 3 minutos.
// Todo es simulado: no se abre ninguna app de pagos ni se mueve dinero.

/** Lo que la demo recuerda de las billeteras, solo en este dispositivo. */
private object LlavesBilletera {
    const val PREFS = "rutautp.persistencia"
    /** Celular de la cuenta Yapo conectada. Vacío: Yapo no está conectado. */
    const val YAPO_CONECTADO = "monedero.yapo.celularConectado.v1"
    /** Último celular escrito en un flujo de recarga. */
    const val ULTIMO_CELULAR = "monedero.billetera.ultimoCelular.v1"

    fun prefs(contexto: Context) = contexto.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** Celular peruano de una billetera: nueve dígitos que empiezan por 9. */
internal object CelularBilletera {
    const val LONGITUD = 9
    fun digitos(texto: String) = texto.filter { it in '0'..'9' }.take(LONGITUD)
    fun esValido(d: String) = d.length == LONGITUD && d.first() == '9' && d.all { it in '0'..'9' }
    fun agrupado(d: String) = d.chunked(3).joinToString(" ")
    fun oculto(d: String) = "••• ••• " + d.takeLast(3)
    fun ocultoAccesible(d: String) = L.f("terminado en {0}", "ending in {0}", d.takeLast(3))
}

/** Recarga registrada en el monedero, con lo que muestra su constancia. */
internal data class RecargaRealizada(
    val importe: Double,
    val billetera: PagoQR.Billetera,
    val celular: String,
    val fecha: Date,
    val operacion: String,
    val saldoFinal: Double
)

private sealed interface PasoRecarga {
    data object Formulario : PasoRecarga
    data class ConectarYapo(val importe: Double) : PasoRecarga
    data class SolicitudPlun(val importe: Double) : PasoRecarga
    data class Constancia(val recarga: RecargaRealizada) : PasoRecarga
}

internal fun solesTexto(importe: Double, decimales: Int = 2): String = "S/ " + String.format(Locale.US, "%.${decimales}f", importe)

/** Botón principal en las pantallas simuladas: más oscuro en claro, claro en oscuro. */
@Composable
internal fun PagoQR.Billetera.colorBoton(): Color {
    val oscuro = OnSurface.luminance() > 0.5f
    return when (this) {
        PagoQR.Billetera.YAPO -> if (oscuro) Color(0xFFC77CE0) else Color(0xFF7C1FA0)
        PagoQR.Billetera.PLUN -> if (oscuro) Color(0xFF5FD9E4) else Color(0xFF00727C)
    }
}

@Composable
internal fun PagoQR.Billetera.colorSobreBoton(): Color = if (OnSurface.luminance() > 0.5f) Color.Black else Color.White

/** Registra la recarga y prepara su constancia; `null` si el monedero la rechaza. */
private suspend fun registrarRecarga(importe: Double, billetera: PagoQR.Billetera, celular: String): RecargaRealizada? {
    if (!MonederoStore.recargar(importe, billetera.nombreMarca)) return null
    return RecargaRealizada(importe, billetera, celular, Date(), String.format(Locale.US, "%08d", (0..99_999_999).random()),
        MonederoStore.saldoCentimos.value / 100.0)
}

private fun mensajeErrorRecarga(): String =
    if (MonederoStore.datosLocalesInvalidos.value) L.t("No se pudieron recuperar los datos del monedero. Las operaciones están bloqueadas y los datos originales se conservan.",
        "Wallet data could not be recovered. Operations are blocked and the original data has been preserved.")
    else L.t("El importe debe ser válido y el saldo no puede superar S/ 1 000 000. No se hicieron cambios.",
        "The amount must be valid and the balance cannot exceed S/ 1,000,000. No changes were made.")

/** Cuenta atrás «2:59»; nunca baja de 0:00. */
private fun cuentaRegresiva(segundos: Long): String { val s = segundos.coerceAtLeast(0); return "%d:%02d".format(s / 60, s % 60) }

private fun cuentaRegresivaAccesible(segundos: Long): String {
    val s = segundos.coerceAtLeast(0)
    return L.f("{0} min {1} s", "{0} min {1} s", (s / 60).toString(), (s % 60).toString())
}

/** Lee en voz alta un cambio de estado con TalkBack. */
@Composable
private fun rememberAnunciar(): (String) -> Unit {
    val vista = LocalView.current
    return remember(vista) { { texto: String -> vista.announceForAccessibility(texto) } }
}

//----Piezas compartidas----

/** Logo de la billetera en una caja cuadrada (MarcaBilletera de iOS). */
@Composable
internal fun MarcaBilletera(billetera: PagoQR.Billetera, lado: Int = 36) {
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(when (billetera) {
            PagoQR.Billetera.YAPO -> com.example.rutautpnative.R.drawable.marca_billetera_yapo
            PagoQR.Billetera.PLUN -> com.example.rutautpnative.R.drawable.marca_billetera_plun
        }),
        contentDescription = null,
        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
        modifier = Modifier.size(lado.dp).clearAndSetSemantics { }
    )
}

/** Botón del monedero (BotonMonederoStyle de iOS). */
@Composable
internal fun BotonBilletera(texto: String, icono: ImageVector? = null, destacado: Boolean = false, marca: PagoQR.Billetera? = null,
    habilitado: Boolean = true, cargando: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val fondo = marca?.colorBoton() ?: if (destacado) OnSurface else SurfaceContainerHigh
    val tinta = marca?.colorSobreBoton() ?: if (destacado) AppBackground else OnSurface
    Row(
        modifier.fillMaxWidth().heightIn(min = 50.dp).clip(RoundedCornerShape(14.dp))
            .background(if (habilitado) fondo else fondo.copy(alpha = .4f))
            .clickable(enabled = habilitado && !cargando, role = Role.Button) { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
    ) {
        if (cargando) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = tinta)
        else icono?.let { Icon(it, null, tint = tinta, modifier = Modifier.size(20.dp)) }
        Text(texto, style = HeadlineXs, color = tinta, textAlign = TextAlign.Center)
    }
}

/** Logo, título y explicación al principio de cada paso. */
@Composable
private fun CabeceraBilletera(billetera: PagoQR.Billetera, titulo: String, detalle: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MarcaBilletera(billetera, 56)
        Text(titulo, style = HeadlineSm, color = OnSurface, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text(detalle, style = BodySm, color = OnSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** Campo del celular: solo dígitos, como mucho nueve. */
@Composable
private fun CampoCelular(celular: String, onCambio: (String) -> Unit, etiqueta: String, error: Boolean) {
    TextField(celular, { onCambio(CelularBilletera.digitos(it)) }, singleLine = true, isError = error,
        placeholder = { Text(L.t("9 dígitos, empieza con 9", "9 digits, starts with 9")) },
        textStyle = BodyMd.copy(fontFeatureSettings = "tnum"),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        colors = TextFieldDefaults.colors(focusedContainerColor = SuperficieAgrupada, unfocusedContainerColor = SuperficieAgrupada,
            errorContainerColor = SuperficieAgrupada, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = etiqueta })
}

/** Pie del campo: una ayuda o, si se intentó seguir con un número incompleto, el error. */
private fun pieCelular(celular: String, mostrarError: Boolean, ayuda: String): String =
    if (mostrarError && !CelularBilletera.esValido(celular)) L.t("Escribe los 9 dígitos de tu celular. Empieza con 9.", "Enter the 9 digits of your phone number. It starts with 9.")
    else ayuda

/** Fila con un símbolo y una explicación corta. */
@Composable
private fun FilaExplicacion(texto: String, icono: ImageVector) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icono, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
        Text(texto, style = BodyMd, color = OnSurface)
    }
}

/** Fila «etiqueta — valor»; con letra grande van una bajo la otra. */
@Composable
internal fun FilaConstancia(etiqueta: String, valor: String, valorAccesible: String? = null, deletrear: Boolean = false) {
    val apilar = LocalDensity.current.fontScale >= 1.5f
    val lectura = valorAccesible ?: if (deletrear) valor.toCharArray().joinToString(" ") else valor
    val mod = Modifier.fillMaxWidth().heightIn(min = 44.dp).clearAndSetSemantics { contentDescription = "$etiqueta: $lectura" }
        .padding(horizontal = 16.dp, vertical = 10.dp)
    if (apilar) Column(mod, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(etiqueta, style = BodySm, color = OnSurfaceVariant)
        Text(valor, style = BodyMdMedium, color = OnSurface)
    } else Row(mod, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(etiqueta, style = BodySm, color = OnSurfaceVariant)
        Text(valor, style = BodyMdMedium.copy(fontFeatureSettings = "tnum"), color = OnSurface, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

/** Barra de un paso: atrás o cancelar a la izquierda y el título centrado. */
@Composable
private fun BarraPaso(titulo: String, izquierda: String?, atras: Boolean, onIzquierda: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(titulo, style = HeadlineXs, color = OnSurface, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 96.dp).semantics { heading() }.then(recordarFocoDeTitulo(titulo)))
        if (izquierda != null) TextButton(onClick = onIzquierda, modifier = Modifier.align(Alignment.CenterStart)) {
            if (atras) Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
            if (atras) Spacer(Modifier.width(4.dp))
            Text(izquierda, style = BodyMdMedium, color = AcentoInterfaz)
        }
    }
}

//----Hoja de recarga----

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecargarSaldoSheet(onDismiss: () -> Unit) {
    val contexto = LocalContext.current
    val prefs = remember { LlavesBilletera.prefs(contexto) }
    val saldo by MonederoStore.saldoCentimos.collectAsState()
    val movimientos by MonederoStore.movimientos.collectAsState()
    val invalido by MonederoStore.datosLocalesInvalidos.collectAsState()
    var elegido by remember { mutableDoubleStateOf(10.0) }
    var billetera by remember { mutableStateOf(PagoQR.Billetera.YAPO) }
    var celularYapo by remember { mutableStateOf(prefs.getString(LlavesBilletera.YAPO_CONECTADO, "").orEmpty()) }
    var paso by remember { mutableStateOf<PasoRecarga>(PasoRecarga.Formulario) }
    var recargando by remember { mutableStateOf(false) }
    var errorRecarga by remember { mutableStateOf(false) }
    var confirmarDesconexion by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val anunciar = rememberAnunciar()
    LaunchedEffect(Unit) { MonederoStore.reintentarLectura() }

    fun mostrarConstancia(r: RecargaRealizada) { paso = PasoRecarga.Constancia(r) }
    fun guardarYapo(celular: String) { celularYapo = celular; prefs.edit().putString(LlavesBilletera.YAPO_CONECTADO, celular).apply() }

    ModalBottomSheet(onDismissRequest = { if (!recargando) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { !recargando }),
        containerColor = AppBackground, dragHandle = null) {
        // El gesto atrás vuelve al formulario; desde la constancia, cierra.
        BackHandler(enabled = paso != PasoRecarga.Formulario) {
            if (paso is PasoRecarga.Constancia) onDismiss() else paso = PasoRecarga.Formulario
        }
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.96f).statusBarsPadding()) {
            when (val actual = paso) {
                PasoRecarga.Formulario -> {
                    BarraPaso(L.t("Recargar saldo", "Top up balance"), L.t("Cancelar", "Cancel"), atras = false) { if (!recargando) onDismiss() }
                    FormularioRecarga(saldo, movimientos, invalido, elegido, { elegido = it }, billetera, { billetera = it }, celularYapo, recargando,
                        onRecargar = {
                            AppHaptics.impacto()
                            when {
                                billetera == PagoQR.Billetera.YAPO && CelularBilletera.esValido(celularYapo) -> if (!recargando) {
                                    // Con Yapo conectado no se aprueba nada más; la pausa imita la respuesta del cobro.
                                    recargando = true
                                    scope.launch {
                                        delay(900)
                                        val recarga = registrarRecarga(elegido, PagoQR.Billetera.YAPO, celularYapo)
                                        recargando = false
                                        if (recarga == null) { errorRecarga = true } else { AppHaptics.exito(); mostrarConstancia(recarga) }
                                    }
                                }
                                billetera == PagoQR.Billetera.YAPO -> paso = PasoRecarga.ConectarYapo(elegido)
                                else -> paso = PasoRecarga.SolicitudPlun(elegido)
                            }
                        },
                        onDesconectar = { confirmarDesconexion = true },
                        onReintentar = MonederoStore::reintentarLectura)
                }
                is PasoRecarga.ConectarYapo -> {
                    BarraPaso(L.t("Conectar Yapo", "Connect Yapo"), L.t("Volver", "Back"), atras = true) { paso = PasoRecarga.Formulario }
                    ConectarYapo(actual.importe, prefs, onConectado = { celular, recarga -> guardarYapo(celular); mostrarConstancia(recarga) })
                }
                is PasoRecarga.SolicitudPlun -> {
                    BarraPaso(L.t("Recargar con Plun", "Top up with Plun"), L.t("Volver", "Back"), atras = true) { paso = PasoRecarga.Formulario }
                    SolicitudPlun(actual.importe, prefs, onAprobada = ::mostrarConstancia)
                }
                is PasoRecarga.Constancia -> {
                    BarraPaso(L.t("Constancia", "Receipt"), null, atras = false) {}
                    ConstanciaRecarga(actual.recarga, onListo = onDismiss)
                }
            }
        }
    }
    if (errorRecarga) AlertDialog(onDismissRequest = { errorRecarga = false },
        title = { Text(L.t("No se pudo recargar", "Unable to top up")) }, text = { Text(mensajeErrorRecarga()) },
        confirmButton = { TextButton(onClick = { errorRecarga = false }) { Text(L.t("Aceptar", "OK")) } })
    if (confirmarDesconexion) AlertDialog(onDismissRequest = { confirmarDesconexion = false },
        title = { Text(L.t("¿Desconectar Yapo?", "Disconnect Yapo?")) },
        text = { Text(L.t("RutaUTP ya no podrá cobrar recargas en tu Yapo. Tu saldo y tus movimientos no cambian.",
            "RutaUTP will no longer be able to charge top-ups to your Yapo. Your balance and activity don't change.")) },
        confirmButton = { TextButton(onClick = {
            confirmarDesconexion = false; guardarYapo(""); AppHaptics.exito()
            anunciar(L.t("Yapo desconectado.", "Yapo disconnected."))
        }) { Text(L.t("Desconectar", "Disconnect"), color = AppError) } },
        dismissButton = { TextButton(onClick = { confirmarDesconexion = false }) { Text(L.t("Cancelar", "Cancel")) } })
}

/** Formulario: saldo, importe, billetera, botón, billetera conectada y movimientos. */
@Composable
internal fun FormularioRecarga(saldo: Long, movimientos: List<MovimientoMonedero>, invalido: Boolean, elegido: Double,
    onImporte: (Double) -> Unit, billetera: PagoQR.Billetera, onBilletera: (PagoQR.Billetera) -> Unit, celularYapo: String,
    recargando: Boolean, onRecargar: () -> Unit, onDesconectar: () -> Unit, onReintentar: () -> Unit) {
    val yapoConectado = CelularBilletera.esValido(celularYapo)
    val escala = LocalDensity.current.fontScale
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)) {
        // Saldo actual y el que quedaría con el importe elegido.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(L.t("SALDO DE DEMOSTRACIÓN", "DEMO BALANCE"), style = BodySmMedium, color = OnSurfaceVariant)
                Text(if (invalido) "S/ —" else solesTexto(saldo / 100.0), maxLines = 1, color = OnSurface,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 34.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                Text(L.f("Saldo tras la recarga: {0}", "Balance after top-up: {0}", solesTexto(saldo / 100.0 + elegido)), style = BodySm, color = OnSurfaceVariant, textAlign = TextAlign.Center)
            }
            Text(L.t("Recarga de demostración: las pantallas de Yapo y Plun son simuladas y no se mueve dinero real. El saldo se guarda solo en este dispositivo.",
                "Demo top-up: the Yapo and Plun screens are simulated and no real money moves. The balance is stored only on this device."),
                style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
        }
        if (invalido) SeccionMenu {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(mensajeErrorRecarga(), style = BodySm, color = OnSurfaceVariant)
                TextButton(onClick = onReintentar) { Text(L.t("Reintentar lectura", "Retry reading"), color = AcentoInterfaz) }
            }
        }
        SeccionMenu(cabecera = L.t("¿CUÁNTO QUIERES RECARGAR?", "HOW MUCH DO YOU WANT TO TOP UP?")) {
            val columnas = when { escala >= 1.8f -> 1; escala >= 1.3f -> 2; else -> 4 }
            Column(Modifier.padding(12.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(5.0, 10.0, 20.0, 50.0).chunked(columnas).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        fila.forEach { importe ->
                            val seleccionado = elegido == importe
                            Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(CircleShape).background(if (seleccionado) OnSurface else SurfaceContainerHigh)
                                .clickable(role = Role.RadioButton) { if (!seleccionado) { AppHaptics.seleccion(); onImporte(importe) } }
                                .semantics { selected = seleccionado }.padding(horizontal = 8.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center) {
                                Text(solesTexto(importe, 0), style = BodyMdMedium.copy(fontFeatureSettings = "tnum"), color = if (seleccionado) AppBackground else OnSurface)
                            }
                        }
                        repeat(columnas - fila.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        SeccionMenu(cabecera = L.t("RECARGAR CON", "TOP UP WITH"), pie = when {
            billetera == PagoQR.Billetera.YAPO && yapoConectado -> L.t("Yapo ya está conectado: la recarga se cobra al instante, sin salir de RutaUTP.",
                "Yapo is already connected: the top-up is charged instantly, without leaving RutaUTP.")
            billetera == PagoQR.Billetera.YAPO -> L.t("La primera vez apruebas la conexión en Yapo. Después recargas con un toque.",
                "The first time, you approve the connection in Yapo. After that, you top up with one tap.")
            else -> L.t("Te llega una solicitud a la app de tu banco y la confirmas allí. Tienes 3 minutos.",
                "A request arrives in your bank's app and you confirm it there. You have 3 minutes.")
        }) {
            PagoQR.Billetera.entries.forEachIndexed { i, opcion ->
                if (i > 0) DivisorSeccion(64)
                val seleccionada = billetera == opcion
                val resumen = when {
                    opcion == PagoQR.Billetera.YAPO && yapoConectado -> L.f("Conectado · {0}", "Connected · {0}", CelularBilletera.oculto(celularYapo))
                    opcion == PagoQR.Billetera.YAPO -> L.t("Se conecta una vez", "Connect it once")
                    else -> L.t("Apruebas cada recarga en tu app", "You approve each top-up in your app")
                }
                val resumenAccesible = if (opcion == PagoQR.Billetera.YAPO && yapoConectado)
                    L.f("Conectado · {0}", "Connected · {0}", CelularBilletera.ocultoAccesible(celularYapo)) else resumen
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .clickable(role = Role.RadioButton) { if (!seleccionada) { AppHaptics.seleccion(); onBilletera(opcion) } }
                    .clearAndSetSemantics {
                        contentDescription = L.f("Recargar con {0}", "Top up with {0}", opcion.nombreMarca) + ". " + resumenAccesible
                        selected = seleccionada; role = Role.RadioButton
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MarcaBilletera(opcion, 36)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(opcion.nombreMarca, style = BodyMd, color = OnSurface)
                        Text(resumen, style = BodySm, color = OnSurfaceVariant)
                    }
                    Icon(Icons.Filled.Check, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp).alpha(if (seleccionada) 1f else 0f))
                }
            }
        }
        val necesitaConectar = billetera == PagoQR.Billetera.YAPO && !yapoConectado
        BotonBilletera(
            texto = when {
                recargando -> L.t("Recargando con Yapo…", "Topping up with Yapo…")
                necesitaConectar -> L.f("Conectar Yapo y recargar {0}", "Connect Yapo and top up {0}", solesTexto(elegido, 0))
                else -> L.f("Recargar {0} con {1}", "Top up {0} with {1}", solesTexto(elegido, 0), billetera.nombreMarca)
            },
            icono = if (necesitaConectar) Icons.Filled.Link else Icons.Filled.AddCircle,
            destacado = true, habilitado = !invalido, cargando = recargando, onClick = onRecargar)
        if (yapoConectado) SeccionMenu(cabecera = L.t("BILLETERA CONECTADA", "CONNECTED WALLET"),
            pie = L.t("RutaUTP solo cobra las recargas que pides. Si desconectas Yapo, tendrás que aprobar la conexión otra vez.",
                "RutaUTP only charges the top-ups you request. If you disconnect Yapo, you'll have to approve the connection again.")) {
            TextButton(onClick = onDesconectar, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 4.dp)) {
                Text(L.t("Desconectar Yapo", "Disconnect Yapo"), color = AppError, modifier = Modifier.fillMaxWidth())
            }
        }
        if (movimientos.isNotEmpty()) SeccionMenu(cabecera = L.t("MOVIMIENTOS RECIENTES", "RECENT ACTIVITY")) {
            movimientos.take(5).forEachIndexed { i, m ->
                if (i > 0) DivisorSeccion(56)
                FilaMovimiento(m)
            }
        }
    }
}

@Composable
private fun FilaMovimiento(m: MovimientoMonedero) {
    val marca = PagoQR.Billetera.entries.firstOrNull { it.nombreMarca == m.origen }
    val descripcion = when {
        !m.esRecarga -> L.t("Pasaje (simulado)", "Fare (simulated)")
        marca != null -> L.f("Recarga con {0}", "Top-up with {0}", marca.nombreMarca)
        else -> L.t("Recarga de demostración", "Demo top-up")
    }
    val fecha = SimpleDateFormat("d MMM, HH:mm", Locale.forLanguageTag(L.codigo)).format(Date((m.fecha * 1000).toLong()))
    val importe = (if (m.importeCentimos > 0) "+" else "−") + solesTexto(kotlin.math.abs(m.importeCentimos) / 100.0)
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            if (marca != null) MarcaBilletera(marca, 28)
            else Icon(if (m.esRecarga) Icons.Filled.ArrowCircleDown else Icons.Filled.DirectionsBus, null,
                tint = if (m.esRecarga) AcentoInterfaz else OnSurfaceVariant, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(descripcion, style = BodyMd, color = OnSurface)
            Text(fecha, style = BodySm, color = OnSurfaceVariant)
        }
        Text(importe, style = BodyMdMedium.copy(fontFeatureSettings = "tnum"), color = if (m.esRecarga) AcentoInterfaz else OnSurface)
    }
}

//----Yapo: conectar una vez----

@Composable
private fun ConectarYapo(importe: Double, prefs: android.content.SharedPreferences, onConectado: (String, RecargaRealizada) -> Unit) {
    var celular by remember { mutableStateOf(prefs.getString(LlavesBilletera.ULTIMO_CELULAR, "").orEmpty()) }
    var mostrarError by remember { mutableStateOf(false) }
    var rechazada by remember { mutableStateOf(false) }
    var simulacion by remember { mutableStateOf(false) }
    var errorRecarga by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val anunciar = rememberAnunciar()
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)) {
        CabeceraBilletera(PagoQR.Billetera.YAPO, L.t("Conecta tu Yapo", "Connect your Yapo"),
            L.t("Lo haces una sola vez. Después, cada recarga se cobra con un toque y sin salir de RutaUTP.",
                "You only do this once. After that, each top-up is charged with one tap, without leaving RutaUTP."))
        if (rechazada) SeccionMenu {
            FilaExplicacion(L.t("Rechazaste la conexión en Yapo. No se cobró nada.", "You declined the connection in Yapo. Nothing was charged."), Icons.Outlined.Cancel)
        }
        SeccionMenu(cabecera = L.t("CELULAR DE YAPO", "YAPO PHONE NUMBER"),
            pie = pieCelular(celular, mostrarError, L.t("Es el número con el que entras a Yapo.", "It's the number you use to sign in to Yapo."))) {
            CampoCelular(celular, { celular = it }, L.t("Celular de Yapo", "Yapo phone number"), mostrarError && !CelularBilletera.esValido(celular))
        }
        SeccionMenu(cabecera = L.t("AL CONECTAR YAPO", "WHEN YOU CONNECT YAPO")) {
            FilaExplicacion(L.t("RutaUTP solo cobra las recargas que tú pides.", "RutaUTP only charges the top-ups you request."), Icons.Outlined.VerifiedUser)
            DivisorSeccion(50)
            FilaExplicacion(L.t("Yapo te avisa de cada cobro.", "Yapo notifies you of every charge."), Icons.Outlined.Notifications)
            DivisorSeccion(50)
            FilaExplicacion(L.t("Puedes desconectarlo cuando quieras.", "You can disconnect it whenever you want."), Icons.Outlined.Cancel)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BotonBilletera(L.t("Continuar en Yapo", "Continue in Yapo"), Icons.AutoMirrored.Filled.OpenInNew, destacado = true) {
                if (!CelularBilletera.esValido(celular)) { mostrarError = true; AppHaptics.impacto(medio = true); return@BotonBilletera }
                prefs.edit().putString(LlavesBilletera.ULTIMO_CELULAR, celular).apply()
                rechazada = false; AppHaptics.impacto(); simulacion = true
            }
            Text(L.f("Primera recarga: {0}. Simulación: se abre una pantalla de ejemplo de Yapo dentro de RutaUTP y no se mueve dinero.",
                "First top-up: {0}. Simulation: a sample Yapo screen opens inside RutaUTP and no money moves.", solesTexto(importe)),
                style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
    if (simulacion) SimulacionBilletera(PagoQR.Billetera.YAPO, conexion = true, importe = importe, celular = celular, venceMs = null,
        onCerrar = { simulacion = false }) { aprobada ->
        simulacion = false
        if (!aprobada) {
            rechazada = true
            anunciar(L.t("Rechazaste la conexión en Yapo. No se cobró nada.", "You declined the connection in Yapo. Nothing was charged."))
        } else scope.launch {
            // Yapo queda conectado solo si la recarga entra.
            val recarga = registrarRecarga(importe, PagoQR.Billetera.YAPO, celular)
            if (recarga == null) errorRecarga = true else { AppHaptics.exito(); onConectado(celular, recarga) }
        }
    }
    if (errorRecarga) AlertDialog(onDismissRequest = { errorRecarga = false },
        title = { Text(L.t("No se pudo recargar", "Unable to top up")) }, text = { Text(mensajeErrorRecarga()) },
        confirmButton = { TextButton(onClick = { errorRecarga = false }) { Text(L.t("Aceptar", "OK")) } })
}

//----Plun: solicitud de pago que vence a los 3 minutos----

private sealed interface EstadoPlun {
    data object Celular : EstadoPlun
    data class Esperando(val venceMs: Long) : EstadoPlun
    data object Vencida : EstadoPlun
    data object Rechazada : EstadoPlun
}

private const val PLAZO_PLUN_MS = 180_000L

@Composable
private fun SolicitudPlun(importe: Double, prefs: android.content.SharedPreferences, onAprobada: (RecargaRealizada) -> Unit) {
    var celular by remember { mutableStateOf(prefs.getString(LlavesBilletera.ULTIMO_CELULAR, "").orEmpty()) }
    var estado by remember { mutableStateOf<EstadoPlun>(EstadoPlun.Celular) }
    var avisoRecibido by remember { mutableStateOf(false) }
    var mostrarError by remember { mutableStateOf(false) }
    var simulacion by remember { mutableStateOf(false) }
    var errorRecarga by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val anunciar = rememberAnunciar()
    val monto = solesTexto(importe)

    fun enviar() {
        if (!CelularBilletera.esValido(celular)) { mostrarError = true; AppHaptics.impacto(medio = true); return }
        prefs.edit().putString(LlavesBilletera.ULTIMO_CELULAR, celular).apply()
        avisoRecibido = false; AppHaptics.impacto()
        estado = EstadoPlun.Esperando(System.currentTimeMillis() + PLAZO_PLUN_MS)
        anunciar(L.t("Solicitud enviada a Plun.", "Request sent to Plun."))
    }
    // Lo que pasa fuera de la app: el aviso llega poco después y, si nadie la confirma, vence.
    LaunchedEffect(estado) {
        val espera = estado as? EstadoPlun.Esperando ?: return@LaunchedEffect
        delay(1_500)
        avisoRecibido = true; AppHaptics.impacto()
        anunciar(L.t("Llegó el aviso de Plun.", "The Plun alert arrived."))
        val restante = espera.venceMs - System.currentTimeMillis()
        if (restante > 0) delay(restante)
        if (estado == espera) {
            estado = EstadoPlun.Vencida; AppHaptics.impacto(medio = true)
            anunciar(L.t("La solicitud venció. No se cobró nada.", "The request expired. Nothing was charged."))
        }
    }
    val (titulo, detalle) = when (estado) {
        EstadoPlun.Celular -> L.t("Paga desde la app de tu banco", "Pay from your bank's app") to
            L.f("Te enviaremos una solicitud de pago de {0}. La confirmas en Plun, dentro de la app de tu banco.",
                "We'll send you a payment request for {0}. You confirm it in Plun, inside your bank's app.", monto)
        is EstadoPlun.Esperando -> L.t("Aprueba la recarga en Plun", "Approve the top-up in Plun") to
            L.f("Enviamos la solicitud al {0}. Tienes 3 minutos para confirmarla.", "We sent the request to {0}. You have 3 minutes to confirm it.",
                CelularBilletera.agrupado(celular))
        EstadoPlun.Vencida -> L.t("La solicitud venció", "The request expired") to
            L.t("Pasaron 3 minutos sin confirmarla. No se cobró nada.", "3 minutes passed without confirming it. Nothing was charged.")
        EstadoPlun.Rechazada -> L.t("Rechazaste la solicitud", "You declined the request") to
            L.t("No se cobró nada. Puedes enviar otra solicitud cuando quieras.", "Nothing was charged. You can send another request whenever you want.")
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)) {
        CabeceraBilletera(PagoQR.Billetera.PLUN, titulo, detalle)
        when (val e = estado) {
            EstadoPlun.Celular -> {
                SeccionMenu(cabecera = L.t("CELULAR AFILIADO A PLUN", "PHONE NUMBER LINKED TO PLUN"),
                    pie = pieCelular(celular, mostrarError, L.t("Es el número que registraste en Plun, dentro de la app de tu banco.",
                        "It's the number you registered in Plun, inside your bank's app."))) {
                    CampoCelular(celular, { celular = it }, L.t("Celular afiliado a Plun", "Phone number linked to Plun"), mostrarError && !CelularBilletera.esValido(celular))
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BotonBilletera(L.f("Enviar solicitud de {0}", "Send request for {0}", monto), Icons.AutoMirrored.Filled.Send, destacado = true) { enviar() }
                    Text(L.t("Simulación: la solicitud y la pantalla de Plun son de ejemplo y no se mueve dinero.",
                        "Simulation: the request and the Plun screen are samples and no money moves."),
                        style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
            is EstadoPlun.Esperando -> {
                val restante by produceState(((e.venceMs - System.currentTimeMillis()) / 1000.0).let { kotlin.math.ceil(it).toLong() }, e) {
                    while (true) { value = kotlin.math.ceil((e.venceMs - System.currentTimeMillis()) / 1000.0).toLong(); delay(500) }
                }
                SeccionMenu {
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp)
                        .clearAndSetSemantics { contentDescription = L.t("Vence en", "Expires in") + ": " + cuentaRegresivaAccesible(restante) }
                        .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.Schedule, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
                        Text(L.t("Vence en", "Expires in"), style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                        Text(cuentaRegresiva(restante), style = BodyMdMedium.copy(fontFeatureSettings = "tnum"), color = OnSurface)
                    }
                }
                if (avisoRecibido) SeccionMenu(cabecera = L.t("ASÍ TE LLEGA EL AVISO", "THIS IS HOW THE ALERT ARRIVES")) {
                    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = L.t("Abre la simulación de Plun", "Opens the Plun simulation")) {
                        AppHaptics.impacto(); simulacion = true
                    }.clearAndSetSemantics {
                        contentDescription = L.f("Aviso de ejemplo de Plun: RutaUTP te pide {0}", "Sample Plun alert: RutaUTP is requesting {0}", monto)
                        role = Role.Button
                    }.padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MarcaBilletera(PagoQR.Billetera.PLUN, 38)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row { Text(PagoQR.Billetera.PLUN.nombreMarca, style = BodyXsMedium, color = OnSurfaceVariant, modifier = Modifier.weight(1f))
                                Text(L.t("ahora", "now"), style = BodyXs, color = OnSurfaceVariant) }
                            Text(L.t("Solicitud de pago", "Payment request"), style = BodySmMedium, color = OnSurface)
                            Text(L.f("RutaUTP te pide {0}. Toca para revisarla.", "RutaUTP is requesting {0}. Tap to review it.", monto), style = BodySm, color = OnSurface)
                        }
                    }
                }
                SeccionMenu(cabecera = L.t("EN LA APP DE TU BANCO", "IN YOUR BANK'S APP")) {
                    FilaExplicacion(L.t("Abre el aviso de Plun o entra a Plun en la app de tu banco.", "Open the Plun alert or go to Plun in your bank's app."), Icons.Filled.LooksOne)
                    DivisorSeccion(50)
                    FilaExplicacion(L.f("Revisa que el monto sea {0} y que lo pida RutaUTP.", "Check that the amount is {0} and that RutaUTP is requesting it.", monto), Icons.Filled.LooksTwo)
                    DivisorSeccion(50)
                    FilaExplicacion(L.t("Confírmalo con tu clave o token.", "Confirm it with your PIN or token."), Icons.Filled.Looks3)
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotonBilletera(L.t("Abrir Plun (simulación)", "Open Plun (simulation)"), Icons.AutoMirrored.Filled.OpenInNew, destacado = true) {
                        AppHaptics.impacto(); simulacion = true
                    }
                    BotonBilletera(L.t("Cancelar solicitud", "Cancel request")) {
                        AppHaptics.impacto(); estado = EstadoPlun.Celular
                        anunciar(L.t("Solicitud cancelada. No se cobró nada.", "Request canceled. Nothing was charged."))
                    }
                }
            }
            EstadoPlun.Vencida, EstadoPlun.Rechazada -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonBilletera(L.t("Enviar otra solicitud", "Send another request"), Icons.Filled.Refresh, destacado = true) { enviar() }
                BotonBilletera(L.t("Cambiar celular", "Change phone number")) { AppHaptics.impacto(); estado = EstadoPlun.Celular }
            }
        }
    }
    val espera = estado as? EstadoPlun.Esperando
    if (simulacion && espera != null) SimulacionBilletera(PagoQR.Billetera.PLUN, conexion = false, importe = importe, celular = celular,
        venceMs = espera.venceMs, onCerrar = { simulacion = false }) { aprobada ->
        simulacion = false
        // Una respuesta que llega con la solicitud vencida o cancelada no cobra.
        if (estado != espera) return@SimulacionBilletera
        if (!aprobada) {
            estado = EstadoPlun.Rechazada; AppHaptics.impacto(medio = true)
            anunciar(L.t("Rechazaste la solicitud. No se cobró nada.", "You declined the request. Nothing was charged."))
        } else scope.launch {
            val recarga = registrarRecarga(importe, PagoQR.Billetera.PLUN, celular)
            if (recarga == null) { estado = EstadoPlun.Celular; errorRecarga = true } else { AppHaptics.exito(); onAprobada(recarga) }
        }
    }
    if (errorRecarga) AlertDialog(onDismissRequest = { errorRecarga = false },
        title = { Text(L.t("No se pudo recargar", "Unable to top up")) }, text = { Text(mensajeErrorRecarga()) },
        confirmButton = { TextButton(onClick = { errorRecarga = false }) { Text(L.t("Aceptar", "OK")) } })
}

//----Constancia de la recarga----

@Composable
private fun ConstanciaRecarga(recarga: RecargaRealizada, onListo: () -> Unit) {
    val fecha = SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(Locale.forLanguageTag(L.codigo), "dMMMyjmm"),
        Locale.forLanguageTag(L.codigo)).format(recarga.fecha)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 24.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.CheckCircle, null, tint = AcentoInterfaz, modifier = Modifier.size(56.dp))
                Text(L.t("Recarga simulada", "Simulated top-up"), style = HeadlineMd, color = OnSurface, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }.then(recordarFocoDeTitulo(recarga.operacion)))
                Text(solesTexto(recarga.importe), maxLines = 1, color = OnSurface,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
                Text(L.f("Recargado con {0}", "Topped up with {0}", recarga.billetera.nombreMarca), style = BodySm, color = OnSurfaceVariant)
                // Junto al monto, para que se vea aunque nadie lea el pie.
                Row(Modifier.clip(CircleShape).background(SurfaceContainerHigh).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Info, null, tint = OnSurface, modifier = Modifier.size(16.dp))
                    Text(L.t("Sin dinero real", "No real money"), style = BodyXsMedium, color = OnSurface)
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SuperficieAgrupada)) {
                FilaConstancia(L.t("Billetera", "Wallet"), recarga.billetera.nombreMarca)
                DivisorSeccion()
                FilaConstancia(L.t("Celular", "Phone number"), CelularBilletera.oculto(recarga.celular), CelularBilletera.ocultoAccesible(recarga.celular))
                DivisorSeccion()
                FilaConstancia(L.t("Fecha y hora", "Date and time"), fecha)
                DivisorSeccion()
                FilaConstancia(L.t("N.º de operación", "Transaction no."), recarga.operacion, deletrear = true)
                DivisorSeccion()
                FilaConstancia(L.t("Nuevo saldo", "New balance"), solesTexto(recarga.saldoFinal))
            }
            Text(L.t("Es una demostración: no se movió dinero real y esta pantalla no sirve como comprobante de pago.",
                "This is a demo: no real money moved and this screen is not proof of payment."),
                style = BodyXs, color = OnSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        BotonBilletera(L.t("Listo", "Done"), destacado = true, modifier = Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
            AppHaptics.impacto(); onListo()
        }
    }
}

//----Pantalla de ejemplo de la billetera (SimulacionBilleteraView de iOS)----
// No es la app de Yapo ni la de Plun, y lo dice: arriba lleva «Simulación» y
// abajo una nota. «RutaUTP» arriba vuelve sin responder, como en la app real.

@Composable
private fun SimulacionBilletera(billetera: PagoQR.Billetera, conexion: Boolean, importe: Double, celular: String, venceMs: Long?,
    onCerrar: () -> Unit, onResponder: (Boolean) -> Unit) {
    var aprobando by remember { mutableStateOf(false) }
    var vencida by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val anunciar = rememberAnunciar()
    val nombre = billetera.nombreMarca
    val restante by produceState(venceMs?.let { kotlin.math.ceil((it - System.currentTimeMillis()) / 1000.0).toLong() } ?: 0L, venceMs) {
        if (venceMs == null) return@produceState
        while (true) { value = kotlin.math.ceil((venceMs - System.currentTimeMillis()) / 1000.0).toLong(); delay(500) }
    }
    // Las solicitudes de pago vencen: pasado el plazo ya no se pueden confirmar.
    LaunchedEffect(venceMs) {
        val vence = venceMs ?: return@LaunchedEffect
        val espera = vence - System.currentTimeMillis()
        if (espera > 0) delay(espera)
        if (!aprobando) { vencida = true; AppHaptics.impacto(medio = true); anunciar(L.t("La solicitud venció.", "The request expired.")) }
    }
    Dialog(onDismissRequest = { if (!aprobando) onCerrar() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(AppBackground).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !aprobando, role = Role.Button) { AppHaptics.impacto(); onCerrar() }
                    .clearAndSetSemantics { contentDescription = L.t("Volver a RutaUTP sin responder", "Back to RutaUTP without answering"); role = Role.Button }
                    .padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = billetera.colorBoton(), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("RutaUTP", style = BodySmMedium, color = billetera.colorBoton())
                }
                Spacer(Modifier.weight(1f))
                Text(L.t("Simulación", "Simulation"), style = BodyXsMedium, color = OnSurface,
                    modifier = Modifier.clip(CircleShape).background(SurfaceContainerHigh).padding(horizontal = 10.dp, vertical = 4.dp))
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MarcaBilletera(billetera, 72)
                    val titulo = if (conexion) L.t("Aprobar compras", "Approve purchases") else L.t("Solicitud de pago", "Payment request")
                    Text(titulo, style = HeadlineMd, color = OnSurface, textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() }.then(recordarFocoDeTitulo(titulo)))
                    Text(if (conexion) L.f("Revisa quién quiere conectarse a tu {0}.", "Review who wants to connect to your {0}.", nombre)
                        else L.f("{0} en la app de tu banco", "{0} in your bank's app", nombre), style = BodySm, color = OnSurfaceVariant, textAlign = TextAlign.Center)
                }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SuperficieAgrupada)) {
                    Row(Modifier.padding(16.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)).background(PrimaryFill), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.DirectionsBus, null, tint = OnPrimaryFill, modifier = Modifier.size(20.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (conexion) L.f("RutaUTP quiere conectarse a tu {0}", "RutaUTP wants to connect to your {0}", nombre)
                                else L.t("RutaUTP te pide un pago", "RutaUTP is requesting a payment"), style = HeadlineXs, color = OnSurface)
                            Text(if (conexion) L.t("Podrá cobrarte las recargas de saldo que pidas en su app.", "It will be able to charge you for the balance top-ups you request in its app.")
                                else L.t("Recarga de saldo para pasajes", "Balance top-up for fares"), style = BodySm, color = OnSurfaceVariant)
                        }
                    }
                    DivisorSeccion()
                    FilaConstancia(L.t("Comercio", "Merchant"), "RutaUTP")
                    DivisorSeccion()
                    FilaConstancia(if (conexion) L.t("Primera recarga", "First top-up") else L.t("Monto", "Amount"), solesTexto(importe))
                    DivisorSeccion()
                    if (conexion) FilaConstancia(L.t("Celular", "Phone number"), CelularBilletera.agrupado(celular))
                    // Cuenta inventada: en la app real es la del banco donde el usuario tiene Plun.
                    else FilaConstancia(L.t("Cuenta de cargo", "Debit account"), L.t("Ahorros •••• 4821", "Savings •••• 4821"),
                        L.t("Ahorros terminada en 4821", "Savings ending in 4821"))
                    if (venceMs != null) {
                        DivisorSeccion()
                        FilaConstancia(L.t("Vence en", "Expires in"), cuentaRegresiva(restante), cuentaRegresivaAccesible(restante))
                    }
                }
                if (vencida) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.TimerOff, null, tint = OnSurface, modifier = Modifier.size(20.dp))
                    Text(L.t("Esta solicitud venció. Vuelve a RutaUTP para pedir otra.", "This request expired. Go back to RutaUTP to ask for another one."),
                        style = BodySmMedium, color = OnSurface)
                }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (conexion) L.f("Si apruebas, RutaUTP aparecerá en tus conexiones de {0} y podrás quitarla cuando quieras.",
                            "If you approve, RutaUTP will appear in your {0} connections and you can remove it whenever you want.", nombre)
                        else L.t("En la app real confirmarías con tu clave o token del banco.", "In the real app you'd confirm with your bank PIN or token."),
                        style = BodyXs, color = OnSurfaceVariant, textAlign = TextAlign.Center)
                    Text(L.f("Pantalla de ejemplo dentro de RutaUTP: no es la app de {0} y no mueve dinero.",
                        "Sample screen inside RutaUTP: it isn't the {0} app and it doesn't move money.", nombre),
                        style = BodyXs, color = OnSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonBilletera(
                    texto = if (aprobando) (if (conexion) L.t("Conectando…", "Connecting…") else L.t("Confirmando…", "Confirming…"))
                        else if (conexion) L.t("Aprobar conexión", "Approve connection") else L.t("Confirmar pago", "Confirm payment"),
                    marca = billetera, habilitado = !vencida, cargando = aprobando) {
                    if (aprobando || vencida) return@BotonBilletera
                    aprobando = true; AppHaptics.impacto(medio = true)
                    // Pausa breve, como la respuesta de la billetera al aprobar.
                    scope.launch { delay(900); onResponder(true) }
                }
                BotonBilletera(L.t("Rechazar", "Decline"), habilitado = !aprobando && !vencida) { AppHaptics.impacto(); onResponder(false) }
            }
        }
    }
}
