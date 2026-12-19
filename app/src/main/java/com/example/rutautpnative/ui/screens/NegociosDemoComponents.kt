package com.example.rutautpnative.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rutautpnative.data.negocios.CuponesStore
import com.example.rutautpnative.data.negocios.LocalRuta
import com.example.rutautpnative.model.CategoriaNegocio
import com.example.rutautpnative.model.Negocio
import com.example.rutautpnative.ui.components.*
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val tinta = Color(0xFF151515)
private val bordePin = Color(0xFFBDBDBD)

internal fun tipoLocal(local: LocalRuta): String = when (local.actividad) {
    "marketplace" -> L.t("Mercado", "Market")
    "supermarket" -> L.t("Supermercado", "Supermarket")
    "poi" -> L.t("Lugar de Google Maps", "Google Maps place")
    "food_court" -> L.t("Patio de comidas", "Food court")
    else -> if (local.categoria == CategoriaNegocio.MENU) L.t("Restaurante", "Restaurant") else local.categoria.etiqueta
}

private fun iconoLocal(local: LocalRuta) = when (local.actividad) {
    "marketplace", "supermarket" -> Icons.Filled.ShoppingBasket
    "poi" -> Icons.Filled.Place
    else -> iconoParaCategoria(local.categoria)
}

@Composable
internal fun BurbujaLocal(local: LocalRuta, seleccionado: Boolean) {
    PinComercio(iconoLocal(local), seleccionado, oferta = false)
}

@Composable
fun NegocioBubbleMarker(negocio: Negocio, seleccionado: Boolean) {
    PinComercio(iconoParaCategoria(negocio.categoria), seleccionado,
        oferta = negocio.cupon?.let { cuponVigente(it.vence) } == true)
}

@Composable
private fun PinComercio(icono: ImageVector, seleccionado: Boolean, oferta: Boolean) {
    val fondo = if (seleccionado) tinta else Color.White
    val diametro = (if (oferta) 38 else 34).dp + if (seleccionado) 4.dp else 0.dp
    // La parte transparente amplía el área táctil sin agrandar el icono.
    Box(Modifier.size(50.dp), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.size(12.dp, 7.dp)) {
            val punta = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2, size.height)
                close()
            }
            drawPath(punta, fondo)
            drawPath(punta, if (seleccionado) tinta else bordePin,
                style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        }
        Box(Modifier.padding(bottom = 5.dp).size(diametro)
            .background(fondo, CircleShape).border(1.dp, if (seleccionado) Color.White else bordePin, CircleShape),
            contentAlignment = Alignment.Center) {
            Icon(icono, null, tint = if (seleccionado) Color.White else tinta,
                modifier = Modifier.size(if (oferta) 20.dp else 17.dp))
            if (oferta) {
                Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-2).dp)
                    .size(18.dp).background(tinta, CircleShape).border(1.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.ConfirmationNumber, null, tint = Color.White,
                        modifier = Modifier.size(13.dp).graphicsLayer { rotationZ = -22f })
                }
            }
        }
    }
}

@Composable
private fun CabeceraLocal(nombre: String, detalle: String, icono: ImageVector, cerrar: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(40.dp).background(SurfaceContainerLow, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icono, null, tint = OnSurface, modifier = Modifier.size(21.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(nombre, style = HeadlineXs, color = OnSurface, modifier = Modifier.semantics { heading() })
            Text(detalle, style = BodyXsMedium, color = OnSurfaceVariant)
        }
        IconButton(onClick = cerrar) {
            Icon(Icons.Filled.Cancel, L.t("Cerrar", "Close"), tint = OnSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FichaLocalRuta(local: LocalRuta, onCerrar: () -> Unit) {
    val contexto = LocalContext.current
    val lugar = local.lugar
    ModalBottomSheet(onDismissRequest = onCerrar, containerColor = AppSurface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            CabeceraLocal(lugar.nombre, tipoLocal(local), iconoLocal(local), onCerrar)
            if (lugar.direccion.isNotBlank()) Text(lugar.direccion, style = BodySm, color = OnSurfaceVariant)
            Button(onClick = {
                val enlace = Uri.parse("https://www.google.com/maps/search/").buildUpon()
                    .appendQueryParameter("api", "1")
                    .appendQueryParameter("query", lugar.lat.toString() + "," + lugar.lon)
                local.idGoogle?.let { enlace.appendQueryParameter("query_place_id", it) }
                try { contexto.startActivity(Intent(Intent.ACTION_VIEW, enlace.build())) }
                catch (_: android.content.ActivityNotFoundException) {
                    Toast.makeText(contexto, L.t("No se pudo abrir el mapa", "Could not open the map"), Toast.LENGTH_SHORT).show()
                }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = OnSurface, contentColor = AppSurface)) {
                Icon(Icons.Filled.Map, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(L.t("Abrir en Google Maps", "Open in Google Maps"))
            }
            Text(if (local.google) "Google Maps" else "© OpenStreetMap contributors", style = BodyXs, color = OnSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NegocioDetalleSheet(negocio: Negocio, onCerrar: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onCerrar, containerColor = SurfaceContainerLow,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
            NegocioDetailCard(negocio, onCerrar)
        }
    }
}

@Composable
private fun NegocioDetailCard(negocio: Negocio, cerrar: () -> Unit) {
    val cupon = negocio.cupon
    val vigente = cupon != null && cuponVigente(cupon.vence)
    val guardados by remember { CuponesStore.observarIds() }.collectAsState(initial = null)
    val guardado = guardados?.contains(negocio.id) == true
    val scope = rememberCoroutineScope()
    val reducir = reducirMovimiento()
    val lector = LocalContext.current.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
    var revelado by rememberSaveable(negocio.id, cupon?.codigo) { mutableStateOf(false) }
    var condiciones by rememberSaveable(negocio.id) { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(SurfaceContainerLowest)) {
        Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val etiqueta = if (negocio.patrocinado) L.t("Patrocinado · Demo", "Sponsored · Demo") else L.t("Demo", "Demo")
            CabeceraLocal(negocio.nombre, etiqueta, iconoParaCategoria(negocio.categoria), cerrar)
            Text(cupon?.detalle?.texto() ?: negocio.promoCorta.texto(),
                style = HeadlineLg.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, lineHeight = 33.sp),
                color = OnSurface)
            if (cupon != null) Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(Icons.Filled.CalendarToday, null, tint = OnSurfaceVariant, modifier = Modifier.size(16.dp))
                val fecha = cupon.vence?.takeIf { it.isNotBlank() }?.let(::formatoVenceCupon)
                Text(when {
                    fecha == null -> L.t("Sin vencimiento", "No expiration date")
                    vigente -> L.f("Válido hasta el {0}", "Valid until {0}", fecha)
                    else -> L.f("Vencido el {0}", "Expired on {0}", fecha)
                }, style = BodySm, color = OnSurfaceVariant)
            }
        }
        if (cupon != null) {
            Perforacion()
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    !vigente -> Unit
                    guardados == null -> Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(22.dp), color = OnSurface)
                    }
                    !revelado && !guardado && !lector -> RaspadoCupon { revelado = true }
                    else -> {
                        CodigoCupon(cupon.codigo, revelado && !reducir && !lector)
                        Button(onClick = {
                            guardando = true
                            error = false
                            revelado = true
                            scope.launch {
                                try { CuponesStore.alternarCupon(negocio) }
                                catch (_: java.io.IOException) { error = true }
                                finally { guardando = false }
                            }
                        }, enabled = !guardando, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (guardado) SurfaceContainerLow else OnSurface,
                                contentColor = if (guardado) OnSurface else SurfaceContainerLowest)) {
                            Icon(if (guardado) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, null,
                                modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (guardado) L.t("Quitar de guardados", "Remove from saved") else L.t("Guardar cupón", "Save coupon"))
                        }
                        if (error) Text(L.t("No se pudo actualizar el cupón", "Could not update coupon"), color = OnSurfaceVariant)
                    }
                }
                if (cupon.condiciones.texto().isNotBlank()) {
                    HorizontalDivider(color = OutlineVariant.copy(alpha = .45f))
                    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { condiciones = !condiciones },
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(L.t("Condiciones", "Terms"), style = BodySmMedium, color = OnSurface, modifier = Modifier.weight(1f))
                        Icon(if (condiciones) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, tint = OnSurfaceVariant)
                    }
                    if (condiciones) Text(cupon.condiciones.texto(), style = BodyXs, color = OnSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Perforacion() {
    val fondo = SurfaceContainerLow
    val linea = OnSurfaceVariant.copy(alpha = .38f)
    Canvas(Modifier.fillMaxWidth().height(34.dp)) {
        val centro = size.height / 2
        drawCircle(fondo, 10.dp.toPx(), Offset(0f, centro))
        drawCircle(fondo, 10.dp.toPx(), Offset(size.width, centro))
        drawLine(linea, Offset(18.dp.toPx(), centro), Offset(size.width - 18.dp.toPx(), centro), 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
    }
}

@Composable
private fun CodigoCupon(codigo: String, festejar: Boolean) {
    val contexto = LocalContext.current
    var copiado by remember { mutableStateOf(false) }
    LaunchedEffect(copiado) { if (copiado) { delay(1600); copiado = false } }
    val barra by produceState<android.graphics.Bitmap?>(null, codigo) {
        value = withContext(Dispatchers.Default) { CodigoBarras.code128(codigo, 720, 160) }
    }
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White).padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            barra?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().height(56.dp)) }
            Text(codigo, style = BodyMdMedium.copy(fontFamily = FontFamily.Monospace, letterSpacing = 1.sp), color = tinta)
        }
        if (festejar) ConfetiCupon(Modifier.matchParentSize())
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(L.t("Código de demostración", "Demo code"), style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.weight(1f))
        TextButton(onClick = {
            contexto.getSystemService(android.content.ClipboardManager::class.java)
                ?.setPrimaryClip(android.content.ClipData.newPlainText("RutaUTP", codigo))
            copiado = true
        }, colors = ButtonDefaults.textButtonColors(contentColor = OnSurface)) {
            Icon(if (copiado) Icons.Filled.Check else Icons.Filled.ContentCopy, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (copiado) L.t("Copiado", "Copied") else L.t("Copiar", "Copy"))
        }
    }
}

@Composable
private fun RaspadoCupon(onRevelar: () -> Unit) {
    var marcas by remember { mutableStateOf<List<Offset>>(emptyList()) }
    val fondo = SurfaceContainerHigh
    Box(Modifier.fillMaxWidth().height(94.dp).clip(RoundedCornerShape(12.dp)).background(fondo)
        .pointerInput(Unit) {
            detectDragGestures { cambio, _ ->
                cambio.consume()
                if (marcas.none { (it - cambio.position).getDistance() < 7.dp.toPx() }) {
                    marcas = marcas + cambio.position
                    if (marcas.size >= 18) onRevelar()
                }
            }
        }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val paso = 9.dp.toPx()
            var x = -size.height
            while (x < size.width) {
                drawLine(tinta.copy(alpha = .05f), Offset(x, size.height), Offset(x + size.height, 0f), 2.dp.toPx())
                x += paso
            }
            marcas.forEach { drawCircle(Color.White.copy(alpha = .58f), 17.dp.toPx(), it) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.TouchApp, null, tint = OnSurface)
            Text(L.t("Raspa para revelar", "Scratch to reveal"), color = OnSurface, style = BodyMdMedium)
        }
    }
    TextButton(onClick = onRevelar, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = OnSurface)) {
        Text(L.t("Revelar sin raspar", "Reveal without scratching"))
    }
}

@Composable
private fun ConfetiCupon(modifier: Modifier) {
    val progreso = remember { Animatable(0f) }
    val color = OnSurface
    LaunchedEffect(Unit) { progreso.animateTo(1f, tween(700)) }
    Canvas(modifier) {
        val p = progreso.value
        if (p >= 1f) return@Canvas
        repeat(24) { i ->
            val angulo = i * 2.399963
            val radio = (.2f + (i % 7) / 12f) * p * size.width
            val x = size.width / 2 + kotlin.math.cos(angulo).toFloat() * radio
            val y = size.height / 2 + kotlin.math.sin(angulo).toFloat() * radio * .6f + p * p * 25.dp.toPx()
            drawCircle(color.copy(alpha = 1 - p), 2.dp.toPx(), Offset(x, y))
        }
    }
}
