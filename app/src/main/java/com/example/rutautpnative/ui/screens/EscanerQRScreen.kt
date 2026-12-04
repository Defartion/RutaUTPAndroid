package com.example.rutautpnative.ui.screens

import com.example.rutautpnative.ui.components.recordarFocoDeTitulo
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.google.accompanist.permissions.shouldShowRationale
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.rutautpnative.data.monedero.MonederoStore
import com.example.rutautpnative.data.monedero.PagoQR
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.Offset
import java.util.concurrent.Executors
import kotlin.math.min

//----Escanner QR real (puerto del EscanerQRView.swift)----
// CameraX ImageAnalysis + ZXing MultiFormatReader: SIN dependencias nuevas.
// Detalles heredados del iOS:
//   - La captura se DETIENE al leer (ahorro de bateria).
//   - Ventana cuadrada con esquinas blancas y linea de barrido animada
//     (respetando "reducir movimiento": quieta si esta activo).
//   - Linterna si el dispositivo la trae.
//   - Tarjeta de resultado parseada con PagoQR.leer (demo + EMVCo) y cobro
//     SIMULADO contra el MonederoStore.
//   - "Probar con un codigo de ejemplo": permite probar sin camara (emulador).

// Paleta oscura: importada de PaletaOscura.kt (compartida, antes duplicada).
// El escaner tiene su fondo apenas mas oscuro que el resto.
private val FondoScanner = Color(0xFF101012)
private val TextoScanner = TextoOscuro
private val TextoScannerVar = TextoOscuroVariante
private val RojoError = RojoPeligro

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun EscanerQRScreen(onCerrar: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val permisoCamara = rememberPermissionState(Manifest.permission.CAMERA)
    val scope = rememberCoroutineScope()
    val datosLocalesInvalidos by MonederoStore.datosLocalesInvalidos.collectAsState()

    var resultado by remember { mutableStateOf<PagoQR.CamposQR?>(null) }
    var textoLeido by remember { mutableStateOf<String?>(null) }
    var analisisActivo by remember { mutableStateOf(true) }
    var linternaDisponible by remember { mutableStateOf(false) }
    var linternaEncendida by remember { mutableStateOf(false) }
    var camaraDisponible by remember { mutableStateOf(true) }
    var lectura by remember { mutableStateOf<com.example.rutautpnative.data.monedero.ResultadoQR?>(null) }
    var pagoEnCurso by remember { mutableStateOf(false) }
    val cerrarEscaner = { if (!pagoEnCurso) onCerrar() }
    val capturaReservada = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    var resultadoPago by remember { mutableStateOf<String?>(null) }
    var camaraRef by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    var ejecutorRef by remember { mutableStateOf<java.util.concurrent.ExecutorService?>(null) }
    var proveedorRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    // Linterna: se aplica a la camara referenciada cuando cambia el toggle.
    LaunchedEffect(linternaEncendida) {
        camaraRef?.cameraControl?.enableTorch(linternaEncendida)
    }

    // LIMPIEZA: apaga el executor y desvincula la cámara al cerrar el
    // escáner (antes: cada apertura dejaba un hilo zombie + la cámara
    // retenida por el lifecycle owner).
    DisposableEffect(Unit) {
        onDispose {
            // Silenciosos a proposito (limpieza de cierre, la pantalla ya se va),
            // pero se loguean para diagnostico de fugas si persisten.
            try {
                proveedorRef?.unbindAll()
            } catch (e: Exception) {
                android.util.Log.w("EscanerQR", "unbindAll en dispose fallo", e)
            }
            try {
                ejecutorRef?.shutdown()
            } catch (e: Exception) {
                android.util.Log.w("EscanerQR", "executor shutdown en dispose fallo", e)
            }
            camaraRef = null
            ejecutorRef = null
            proveedorRef = null
        }
    }

    fun procesarLectura(texto: String) {
        if (!capturaReservada.compareAndSet(false, true)) return
        // La captura se detiene al leer (iOS idem).
        analisisActivo = false
        textoLeido = texto
        resultado = PagoQR.leer(texto)
        lectura = com.example.rutautpnative.data.monedero.ResultadoQR(resultado!!)
        resultadoPago = null
        mensajePago = null
    }

    // "Escanear otro": reactiva el analisis y limpia el resultado.
    fun reanudar() {
        if (pagoEnCurso) return
        lectura = null
        capturaReservada.set(false)
        resultado = null
        textoLeido = null
        resultadoPago = null
        mensajePago = null
        avisoFoto = null
        analisisActivo = true
    }

    var avisoFoto by remember { mutableStateOf<String?>(null) }
    var mensajePago by remember { mutableStateOf<String?>(null) }
    var constancia by remember { mutableStateOf<ConstanciaPagoQR?>(null) }
    var camaraLista by remember { mutableStateOf(false) }
    var permisoPedido by remember { mutableStateOf(false) }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null || pagoEnCurso) return@rememberLauncherForActivityResult
        scope.launch {
            val texto = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val opciones = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opciones) }
                    var muestra = 1
                    while (maxOf(opciones.outWidth, opciones.outHeight) / muestra > 1600) muestra *= 2
                    opciones.inJustDecodeBounds = false; opciones.inSampleSize = muestra
                    val imagen = context.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opciones) }
                        ?: return@runCatching null
                    try {
                        val pixeles = IntArray(imagen.width * imagen.height)
                        imagen.getPixels(pixeles, 0, imagen.width, 0, 0, imagen.width, imagen.height)
                        val fuente = com.google.zxing.RGBLuminanceSource(imagen.width, imagen.height, pixeles)
                        com.google.zxing.MultiFormatReader().decode(com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(fuente))).text
                    } finally { imagen.recycle() }
                }.getOrNull()
            }
            if (texto == null) avisoFoto = L.t("No se encontró un QR en esa imagen.", "No QR code was found in that image.") else { reanudar(); procesarLectura(texto) }
        }
    }

    Dialog(onDismissRequest = cerrarEscaner, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(FondoScanner)) {

            //----Preview de camara + analisis----
            if (permisoCamara.status.isGranted && camaraDisponible) {
                AndroidView(
                    factory = { ctx ->
                        val vista = PreviewView(ctx)
                        val proveedorFuturo = ProcessCameraProvider.getInstance(ctx)
                        proveedorFuturo.addListener({
                            try {
                                val proveedor = proveedorFuturo.get()
                                proveedorRef = proveedor
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(vista.surfaceProvider)
                                }
                                val analisis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                val ejecutor = Executors.newSingleThreadExecutor()
                                ejecutorRef = ejecutor
                                analisis.setAnalyzer(ejecutor) { imagen ->
                                    if (analisisActivo) {
                                        decodificarQR(imagen)?.let { texto ->
                                            imagen.close()
                                            vista.post { procesarLectura(texto) }
                                        } ?: imagen.close()
                                    } else {
                                        imagen.close()
                                    }
                                }
                                val camara = proveedor.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analisis
                                )
                                camaraRef = camara
                                camaraLista = true
                                linternaDisponible = camara.cameraInfo.hasFlashUnit()
                            } catch (e: Exception) {
                                camaraDisponible = false
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        vista
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            //----Ventana de escaneo (esquinas + linea de barrido)----
            if (resultado == null && permisoCamara.status.isGranted && camaraDisponible) {
                val transicion = rememberInfiniteTransition(label = "barrido")
                val posicion by transicion.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1400, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "linea"
                )
                val lado = with(androidx.compose.ui.platform.LocalConfiguration.current) {
                    min(screenWidthDp, screenHeightDp).dp * 0.62f
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(lado)
                ) {
                    // Esquinas blancas de la ventana.
                    EsquinasVentana()
                    // Linea de barrido (el recorrido usa el tamano del canvas).
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val y = size.height * posicion
                        drawLine(
                            color = Color.White.copy(alpha = 0.9f),
                            start = Offset(8f, y),
                            end = Offset(size.width - 8f, y),
                            strokeWidth = 2.5f
                        )
                    }
                }
            }

            //----Barra superior: cerrar, título y linterna (botones redondos de iOS)----
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                BotonRedondoQR(Icons.Filled.Close, L.t("Cerrar", "Close"), habilitado = !pagoEnCurso) { cerrarEscaner() }
                Text(L.t("Escanear QR", "Scan QR"), style = HeadlineSm, color = Color.White, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).semantics { heading() })
                if (linternaDisponible) BotonRedondoQR(if (linternaEncendida) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                    if (linternaEncendida) L.t("Apagar linterna", "Turn off flashlight") else L.t("Encender linterna", "Turn on flashlight"),
                    encendido = linternaEncendida) { linternaEncendida = !linternaEncendida }
                else Spacer(Modifier.size(40.dp))
            }

            //----Panel inferior por estado----
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val elegirFotos = { com.example.rutautpnative.ui.components.AppHaptics.impacto(); avisoFoto = null; galeria.launch("image/*") }
                val campos = resultado
                when {
                    campos != null -> TarjetaResultadoQR(campos, textoLeido.orEmpty(), lectura, pagoEnCurso, datosLocalesInvalidos, mensajePago,
                        onPagar = { importe ->
                            val autorizada = lectura
                            if (autorizada != null && autorizada.reservarPago()) {
                                pagoEnCurso = true
                                scope.launch {
                                    val ok = try { MonederoStore.cobrarPasaje(importe) } finally { pagoEnCurso = false }
                                    if (ok) {
                                        com.example.rutautpnative.ui.components.AppHaptics.exito()
                                        // Tras pagar, como en las billeteras: la constancia ocupa la pantalla.
                                        constancia = ConstanciaPagoQR(importe, java.util.Date(), campos.titular, campos.billetera?.nombreMarca,
                                            String.format(java.util.Locale.US, "%08d", (0..99_999_999).random()))
                                    } else {
                                        com.example.rutautpnative.ui.components.AppHaptics.impacto(medio = true)
                                        mensajePago = when {
                                            MonederoStore.datosLocalesInvalidos.value -> L.t("No se pudieron recuperar los datos del monedero. Las operaciones están bloqueadas y los datos originales se conservan.",
                                                "Wallet data could not be recovered. Operations are blocked and the original data has been preserved.")
                                            MonederoStore.saldoCentimos.value < kotlin.math.round(importe * 100) -> L.t("Saldo insuficiente. Recarga para continuar.", "Not enough balance. Top up to continue.")
                                            else -> L.t("No se pudo completar el pago. Inténtalo de nuevo.", "The payment could not be completed. Try again.")
                                        }
                                    }
                                }
                            }
                        },
                        onEscanearOtro = { com.example.rutautpnative.ui.components.AppHaptics.impacto(); reanudar() })

                    !permisoCamara.status.isGranted -> TarjetaAvisoQR(Icons.Filled.CameraAlt, L.t("Sin permiso de cámara", "No camera permission"),
                        L.t("Activa el acceso a la cámara en Ajustes para escanear un QR.", "Turn on camera access in Settings to scan a QR."),
                        avisoFoto, onFotos = elegirFotos, onEjemplo = { procesarLectura(PagoQR.cargaUtil(PagoQR.cuentaDemo, 2.50)) }) {
                        // La primera vez se pide el permiso; después, solo Ajustes puede darlo.
                        val abrirAjustes = permisoPedido && !permisoCamara.status.shouldShowRationale
                        Box(Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(12.dp)).background(PrimaryFill)
                            .clickable(role = Role.Button) {
                                if (abrirAjustes) runCatching {
                                    context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        android.net.Uri.fromParts("package", context.packageName, null)))
                                } else { permisoPedido = true; permisoCamara.launchPermissionRequest() }
                            }, contentAlignment = Alignment.Center) {
                            Text(if (abrirAjustes) L.t("Abrir Ajustes", "Open Settings") else L.t("Dar permiso", "Grant permission"),
                                style = BodySmMedium, color = OnPrimaryFill)
                        }
                    }

                    !camaraDisponible -> TarjetaAvisoQR(Icons.Filled.NoPhotography, L.t("Cámara no disponible", "Camera unavailable"),
                        L.t("Este dispositivo no puede escanear. En el simulador no hay cámara; puedes probar con un código de ejemplo.",
                            "This device can't scan. The simulator has no camera; you can try with a sample code."),
                        avisoFoto, onFotos = elegirFotos, onEjemplo = { procesarLectura(PagoQR.cargaUtil(PagoQR.cuentaDemo, 2.50)) }) {}

                    !camaraLista -> {
                        CircularProgressIndicator(Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                        CapsulaQR(L.t("Preparando la cámara…", "Preparing the camera…"))
                    }

                    else -> {
                        CapsulaQR(avisoFoto ?: L.t("Apunta al QR del cobrador", "Point at the collector's QR"))
                        Row(Modifier.heightIn(min = 44.dp).clip(CircleShape).background(Color.White.copy(alpha = .18f))
                            .clickable(role = Role.Button, onClickLabel = L.t("Busca un QR en una captura o una foto guardada.", "Looks for a QR code in a saved screenshot or photo.")) { elegirFotos() }
                            .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.PhotoLibrary, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text(L.t("Elegir de Fotos", "Choose from Photos"), style = BodySmMedium, color = Color.White)
                        }
                    }
                }
            }

            // Constancia del pago: «Listo» vuelve al perfil y «Escanear otro», a la cámara.
            constancia?.let { c ->
                ConstanciaPagoQRVista(c, onListo = { constancia = null; onCerrar() }, onEscanearOtro = { constancia = null; reanudar() })
            }
        }
    }
}

//----Piezas----

/** Datos de la constancia de un pago simulado (ConstanciaPago de iOS). */
private data class ConstanciaPagoQR(val importe: Double, val fecha: java.util.Date, val cobrador: String?, val billetera: String?, val operacion: String) {
    /** Nombre e inicial del apellido («Joaquín D.»), como hacen las billeteras. */
    val cobradorVisible: String?
        get() {
            val partes = cobrador?.trim()?.split(Regex("\\s+"))?.filter { it.isNotEmpty() } ?: return null
            val nombre = partes.firstOrNull() ?: return null
            val apellido = partes.drop(1).firstOrNull { it.first().isLetter() } ?: return nombre
            return "$nombre ${apellido.first()}."
        }
}

@Composable
private fun BotonRedondoQR(icono: androidx.compose.ui.graphics.vector.ImageVector, etiqueta: String, encendido: Boolean = false,
    habilitado: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = .18f))
        .clickable(enabled = habilitado, role = Role.Button) { com.example.rutautpnative.ui.components.AppHaptics.impacto(); onClick() }
        .semantics { contentDescription = etiqueta }, contentAlignment = Alignment.Center) {
        Icon(icono, null, tint = if (encendido) AcentoInterfaz else Color.White, modifier = Modifier.size(20.dp))
    }
}

/** Pista en cápsula translúcida sobre la cámara. */
@Composable
private fun CapsulaQR(texto: String) {
    Text(texto, style = BodySm, color = Color.White.copy(alpha = .9f), textAlign = TextAlign.Center,
        modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = .18f)).padding(horizontal = 14.dp, vertical = 9.dp))
}

/** Aviso cuando no se puede escanear, con Fotos y un código de ejemplo. */
@Composable
private fun TarjetaAvisoQR(icono: androidx.compose.ui.graphics.vector.ImageVector, titulo: String, detalle: String, avisoFoto: String?,
    onFotos: () -> Unit, onEjemplo: () -> Unit, accion: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AppSurface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icono, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
            Text(titulo, style = HeadlineSm, color = OnSurface, modifier = Modifier.semantics { heading() })
        }
        Text(detalle, style = BodySm, color = OnSurfaceVariant)
        accion()
        Row(Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceContainerLow)
            .clickable(role = Role.Button, onClickLabel = L.t("Busca un QR en una captura o una foto guardada.", "Looks for a QR code in a saved screenshot or photo.")) { onFotos() }
            .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            Icon(Icons.Filled.PhotoLibrary, null, tint = OnSurface, modifier = Modifier.size(18.dp))
            Text(L.t("Elegir de Fotos", "Choose from Photos"), style = BodySmMedium, color = OnSurface)
        }
        avisoFoto?.let { Text(it, style = BodyXs, color = OnSurfaceVariant) }
        // Salida para probar el flujo sin cámara (emulador o permiso denegado).
        Box(Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceContainerLow)
            .drawBehind {
                drawRoundRect(color = Outline.copy(alpha = .4f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
            }
            .clickable(role = Role.Button) { com.example.rutautpnative.ui.components.AppHaptics.impacto(medio = true); onEjemplo() },
            contentAlignment = Alignment.Center) {
            Text(L.t("Probar con un código de ejemplo", "Try a sample code"), style = BodySmMedium, color = OnSurface)
        }
    }
}

/** Lo leído, lo que se pudo entender y el pago simulado. */
@Composable
private fun TarjetaResultadoQR(campos: PagoQR.CamposQR, texto: String, lectura: com.example.rutautpnative.data.monedero.ResultadoQR?, pagoEnCurso: Boolean,
    datosInvalidos: Boolean, mensajePago: String?, onPagar: (Double) -> Unit, onEscanearOtro: () -> Unit) {
    val subtitulo = when {
        !campos.esPago -> L.t("Código sin formato de pago", "Code without payment format")
        campos.billetera != null -> L.f("QR de pago · {0}", "Payment QR · {0}", campos.billetera.nombreMarca)
        else -> L.t("QR de pago", "Payment QR")
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(AppSurface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.CheckCircle, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
            Column(Modifier.semantics(mergeDescendants = true) { heading() }.then(recordarFocoDeTitulo(campos)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(L.t("Código leído", "Code read"), style = HeadlineSm, color = OnSurface)
                Text(subtitulo, style = BodyXs, color = OnSurfaceVariant)
            }
        }
        if (campos.esPago) Column {
            campos.billetera?.let { FilaResultado(L.t("Billetera", "Wallet"), it.nombreMarca) }
            campos.titular?.let { FilaResultado(L.t("Cobra", "Payee"), it) }
            campos.celular?.let { FilaResultado(L.t("Celular", "Phone"), it) }
            campos.importe?.let { FilaResultado(L.t("Importe", "Amount"), campos.importeTexto) }
            campos.moneda?.let { val m = it.trim().uppercase(java.util.Locale.ROOT); FilaResultado(L.t("Moneda", "Currency"), m.ifEmpty { L.t("Sin indicar", "Not specified") }) }
            campos.ciudad?.let { FilaResultado(L.t("Ciudad", "City"), it) }
        } else Text(texto, style = BodySm, color = OnSurfaceVariant, maxLines = 4, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        val importe = lectura?.importeParaPago
        if (importe != null) Row(
            Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(RoundedCornerShape(14.dp)).background(PrimaryContainer.copy(alpha = if (pagoEnCurso || datosInvalidos) .5f else 1f))
                .clickable(enabled = !pagoEnCurso && !datosInvalidos, role = Role.Button) { onPagar(importe) }.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            if (pagoEnCurso) CircularProgressIndicator(Modifier.size(16.dp), color = OnPrimaryFill, strokeWidth = 2.dp)
            else Icon(Icons.Filled.DirectionsBus, null, tint = OnPrimaryFill, modifier = Modifier.size(16.dp))
            Text(L.f("Pagar {0} (simulado)", "Pay {0} (simulated)", solesTexto(importe)), style = BodySmMedium, color = OnPrimaryFill)
        } else if (campos.esPago) lectura?.errorParaPago?.let { Text(it, style = BodySm, color = OnSurfaceVariant) }
        mensajePago?.let { Text(it, style = BodyXs, color = OnSurfaceVariant, modifier = recordarFocoDeTitulo(it)) }
        Box(Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceContainerLow)
            .clickable(enabled = !pagoEnCurso, role = Role.Button) { onEscanearOtro() }, contentAlignment = Alignment.Center) {
            Text(L.t("Escanear otro", "Scan another"), style = BodySmMedium, color = OnSurface)
        }
    }
}

/** Constancia del pago (ConstanciaPagoView de iOS), sin botón para compartir. */
@Composable
private fun ConstanciaPagoQRVista(c: ConstanciaPagoQR, onListo: () -> Unit, onEscanearOtro: () -> Unit) {
    val idioma = java.util.Locale.forLanguageTag(L.codigo)
    val fecha = java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(idioma, "dMMMyjmm"), idioma).format(c.fecha)
    Column(Modifier.fillMaxSize().background(AppBackground).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp).padding(top = 32.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.CheckCircle, null, tint = AcentoInterfaz, modifier = Modifier.size(56.dp))
                Text(L.t("Pago simulado", "Simulated payment"), style = HeadlineMd, color = OnSurface, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }.then(recordarFocoDeTitulo(c.operacion)))
                Text(solesTexto(c.importe), maxLines = 1, color = OnSurface,
                    style = androidx.compose.ui.text.TextStyle(fontSize = 36.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontFeatureSettings = "tnum"))
                Text(L.t("Pasaje de micro", "Bus fare"), style = BodySm, color = OnSurfaceVariant)
                Row(Modifier.clip(CircleShape).background(SurfaceContainerHigh).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Info, null, tint = OnSurface, modifier = Modifier.size(16.dp))
                    Text(L.t("Sin dinero real", "No real money"), style = BodyXsMedium, color = OnSurface)
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SuperficieAgrupada)) {
                c.cobradorVisible?.let { FilaConstancia(L.t("Cobrador", "Collector"), it); com.example.rutautpnative.ui.components.DivisorSeccion() }
                c.billetera?.let { FilaConstancia(L.t("Billetera", "Wallet"), it); com.example.rutautpnative.ui.components.DivisorSeccion() }
                FilaConstancia(L.t("Fecha y hora", "Date and time"), fecha)
                com.example.rutautpnative.ui.components.DivisorSeccion()
                FilaConstancia(L.t("N.º de operación", "Transaction no."), c.operacion, deletrear = true)
                com.example.rutautpnative.ui.components.DivisorSeccion()
                FilaConstancia(L.t("Pagado con", "Paid with"), L.t("Saldo de demostración", "Demo balance"))
            }
            Text(L.t("Es una demostración: no se movió dinero real y esta pantalla no sirve como comprobante de pago.",
                "This is a demo: no real money moved and this screen is not proof of payment."),
                style = BodyXs, color = OnSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BotonBilletera(L.t("Listo", "Done"), destacado = true) { com.example.rutautpnative.ui.components.AppHaptics.impacto(); onListo() }
            BotonBilletera(L.t("Escanear otro", "Scan another"), Icons.Filled.QrCodeScanner) { com.example.rutautpnative.ui.components.AppHaptics.impacto(); onEscanearOtro() }
        }
    }
}

@Composable
private fun FilaResultado(clave: String, valor: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).clearAndSetSemantics { contentDescription = "$clave: $valor" },
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(clave, style = BodyXs, color = OnSurfaceVariant)
        Text(valor, style = BodySmMedium, color = OnSurface, modifier = Modifier.weight(1f), maxLines = 1, textAlign = TextAlign.End)
    }
}

@Composable
private fun EsquinasVentana() {
    val largo = 22.dp
    val grueso = 3.dp
    val color = Color.White
    Box(modifier = Modifier.fillMaxSize()) {
        // Cuatro esquinas en L.
        Box(Modifier.align(Alignment.TopStart).size(largo, grueso).background(color))
        Box(Modifier.align(Alignment.TopStart).size(grueso, largo).background(color))
        Box(Modifier.align(Alignment.TopEnd).size(largo, grueso).background(color))
        Box(Modifier.align(Alignment.TopEnd).size(grueso, largo).background(color))
        Box(Modifier.align(Alignment.BottomStart).size(largo, grueso).background(color))
        Box(Modifier.align(Alignment.BottomStart).size(grueso, largo).background(color))
        Box(Modifier.align(Alignment.BottomEnd).size(largo, grueso).background(color))
        Box(Modifier.align(Alignment.BottomEnd).size(grueso, largo).background(color))
    }
}

//----Decodificacion ZXing del frame YUV----
// Plano Y con su rowStride (el dataWidth del LuminanceSource): soporta
// camaras con padding por fila.
private fun decodificarQR(imagen: ImageProxy): String? = try {
    val plano = imagen.planes[0]
    val buffer = plano.buffer
    val rowStride = plano.rowStride
    val ancho = imagen.width
    val alto = imagen.height
    val datos = ByteArray(rowStride * (alto - 1) + ancho)
    buffer.get(datos)
    val fuente = PlanarYUVLuminanceSource(datos, rowStride, alto, 0, 0, ancho, alto, false)
    val lector = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true
            )
        )
    }
    lector.decodeWithState(BinaryBitmap(com.google.zxing.common.HybridBinarizer(fuente)))?.text
} catch (e: Exception) {
    // Frame sin QR: normal, se intentara en el siguiente.
    null
}
