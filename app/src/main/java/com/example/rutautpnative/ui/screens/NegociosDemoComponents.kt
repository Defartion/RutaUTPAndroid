package com.example.rutautpnative.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.negocios.CuponesStore
import com.example.rutautpnative.model.Negocio
import com.example.rutautpnative.ui.components.cuponVigente
import com.example.rutautpnative.ui.components.formatoVenceCupon
import com.example.rutautpnative.ui.components.iconoParaCategoria
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

//----Componentes de negocios demo (burbuja + tarjeta de detalle)----
// Puerto de NegociosComponents.swift. Vivia dentro de NavegacionScreen; se
// extrajo a su propio archivo porque en iOS pertenecen a la pantalla
// TrackingDemo (Fase 10), donde se reutilizaran.

@Composable
fun NegocioBubbleMarker(negocio: Negocio, seleccionado: Boolean) {
    val color = negocio.categoria.color
    val escala by animateFloatAsState(
        targetValue = if (seleccionado) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "burbujaEscala"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.graphicsLayer { scaleX = escala; scaleY = escala }
    ) {
        // Etiqueta con el nombre (solo si está seleccionado)
        if (seleccionado) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(negocio.nombre, style = LabelCapsSm, color = Color.Black, maxLines = 1)
            }
            Spacer(Modifier.height(4.dp))
        }

        Box {
            // Cuadrado 44dp con gradiente del color de la categoría y borde blanco
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(listOf(color, color.copy(alpha = 0.75f)))
                    )
                    .border(3.dp, Color.White, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(iconoParaCategoria(negocio.categoria), null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            // Insignia de ticket si tiene cupón vigente
            val cupon = negocio.cupon
            if (cupon != null && cuponVigente(cupon.vence)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 4.dp, y = 4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.ConfirmationNumber, null, tint = color, modifier = Modifier.size(14.dp))
                }
            }
        }

        // Cola (triángulo) del globo, del color de la categoría.
        Canvas(modifier = Modifier.size(width = 14.dp, height = 7.dp)) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(path, color)
        }
    }
}

//----Tarjeta de detalle de negocio (NegocioDetailCard)----
@Composable
fun NegocioDetailCard(
    negocio: Negocio,
    desde: LatLng,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    // Cupones guardados (reactivo: "Guardar cupón" → "Guardado" sin reiniciar).
    val idsGuardados by CuponesStore.observarIds().collectAsState(initial = emptySet())
    val guardado = negocio.id in idsGuardados

    val cupon = negocio.cupon
    val vigente = cuponVigente(cupon?.vence)

    val metros = GTFSRepository.distanciaMetros(desde, LatLng(negocio.latitud, negocio.longitud))
    val textoDistancia = com.example.rutautpnative.ui.components.formatoDistancia(metros)

    // Confirmación de copiado (~1.6 s, como la referencia).
    var copiado by remember { mutableStateOf(false) }
    LaunchedEffect(copiado) {
        if (copiado) { delay(1600); copiado = false }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceContainerLowest),
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            //----Encabezado: ícono, nombre, rating, cerrar----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(negocio.categoria.color),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(iconoParaCategoria(negocio.categoria), null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(negocio.nombre, style = HeadlineSm, color = OnSurface)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(negocio.categoria.etiqueta, style = BodySm, color = OnSurfaceVariant)
                        negocio.calificacion?.let { cal ->
                            Text("  ·  ", style = BodySm, color = OnSurfaceVariant)
                            Icon(Icons.Filled.Star, null, tint = Color(0xFFF9A825), modifier = Modifier.size(14.dp))
                            Text("%.1f".format(cal), style = BodySm, color = OnSurfaceVariant)
                        }
                    }
                }
                IconButton(onClick = onCerrar) {
                    Icon(Icons.Filled.Close, "Cerrar", tint = OnSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(12.dp))

            //----Dirección + distancia + horario----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Place, null, tint = OnSurfaceVariant, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text("${negocio.direccion} · $textoDistancia", style = BodySm, color = OnSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, null, tint = OnSurfaceVariant, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(negocio.horario.texto(), style = BodySm, color = OnSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))

            //----Promo----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PrimaryContainer.copy(alpha = 0.14f))
                    .padding(12.dp)
            ) {
                Text(negocio.promoDetalle.texto(), style = BodySm, color = OnSurface)
            }

            //----Cupón----
            if (cupon != null) {
                var revelado by remember(negocio.id, cupon.codigo) { mutableStateOf(false) }
                Spacer(Modifier.height(12.dp))
                Divider()
                Spacer(Modifier.height(12.dp))

                Text(cupon.detalle.texto(), style = BodyMdMedium, color = OnSurface)
                Spacer(Modifier.height(4.dp))
                Text(cupon.condiciones.texto(), style = BodySm, color = OnSurfaceVariant)
                if (!cupon.vence.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        L.t("Vence: ", "Expires: ") + formatoVenceCupon(cupon.vence),
                        style = BodySm,
                        color = OnSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))

                if (vigente && !revelado) RaspadoCupon { revelado = true }
                if (vigente && revelado) {
                    val barra by produceState<android.graphics.Bitmap?>(null, cupon.codigo) {
                        value = withContext(Dispatchers.Default) { com.example.rutautpnative.ui.components.CodigoBarras.code128(cupon.codigo, 720, 160) }
                    }
                    Box(Modifier.fillMaxWidth()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(L.t("Cupón demo", "Demo coupon"), style = LabelCapsMd, color = Color.Black)
                                barra?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().height(64.dp)) }
                                Text(cupon.codigo, style = BodySmMedium, color = Color.Black)
                            }
                        }
                        ConfetiCupon(Modifier.matchParentSize())
                    }
                }

                // Código + copiar (deshabilitado si venció)
                if (!vigente || revelado) Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceContainerHigh)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            cupon.codigo,
                            style = BodyMdMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                            color = if (vigente) OnSurface else OnSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            clipboard.setText(androidx.compose.ui.text.AnnotatedString(cupon.codigo))
                            copiado = true
                        },
                        enabled = vigente
                    ) {
                        Icon(
                            if (copiado) Icons.Filled.Check else Icons.Filled.ContentCopy,
                            null,
                            tint = if (copiado) Tertiary else AppPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (copiado) L.t("Copiado", "Copied") else L.t("Copiar", "Copy"), style = BodySm, color = if (copiado) Tertiary else AppPrimary)
                    }
                }

                //----Guardar cupón (persistente)----
                if (vigente) {
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { scope.launch { CuponesStore.alternarCupon(negocio) } },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = if (guardado)
                            ButtonDefaults.buttonColors(containerColor = SecondaryContainer)
                        else
                            ButtonDefaults.buttonColors(containerColor = AppPrimary)
                    ) {
                        Icon(
                            if (guardado) Icons.Filled.CheckCircle else Icons.Filled.ConfirmationNumber,
                            null,
                            tint = if (guardado) OnSecondaryContainer else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (guardado) L.t("Guardado", "Saved") else L.t("Guardar cupón", "Save coupon"),
                            style = BodyMdMedium,
                            color = if (guardado) OnSecondaryContainer else Color.White
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NegocioDetalleSheet(negocio: Negocio, desde: LatLng, onCerrar: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onCerrar, containerColor = AppSurface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { NegocioDetailCard(negocio, desde, onCerrar) }
    }
}

@Composable
private fun RaspadoCupon(onRevelar: () -> Unit) {
    var marcas by remember { mutableStateOf<List<androidx.compose.ui.geometry.Offset>>(emptyList()) }
    val colorFondo = SurfaceContainerHigh
    Box(Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(12.dp)).background(colorFondo)
        .pointerInput(Unit) {
            detectDragGestures { cambio, _ ->
                cambio.consume()
                marcas = marcas + cambio.position
                if (marcas.size >= 24) onRevelar()
            }
        }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            marcas.forEach { drawCircle(Color.White.copy(alpha = .75f), radius = 20.dp.toPx(), center = it) }
        }
        TextButton(onClick = onRevelar) { Text(L.t("Revelar cupón", "Reveal coupon"), style = BodyMdMedium) }
    }
}

@Composable
private fun ConfetiCupon(modifier: Modifier) {
    val progreso = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progreso.animateTo(1f, tween(850)) }
    val colores = listOf(Color(0xFFFFC34A), Color(0xFFF45579), Color(0xFF42C6A8), Color(0xFF7463D7))
    if (progreso.value < 1f) Canvas(modifier) {
        val p = progreso.value
        repeat(38) { i ->
            val angulo = i * 2.399963
            val radio = (0.2f + (i % 7) / 12f) * p * size.width
            val x = size.width / 2 + kotlin.math.cos(angulo).toFloat() * radio
            val y = size.height / 2 + kotlin.math.sin(angulo).toFloat() * radio * .6f + p * p * 25.dp.toPx()
            drawCircle(colores[i % colores.size].copy(alpha = 1 - p), 3.dp.toPx(), androidx.compose.ui.geometry.Offset(x, y))
        }
    }
}
