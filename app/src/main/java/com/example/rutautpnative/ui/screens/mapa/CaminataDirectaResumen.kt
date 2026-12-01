package com.example.rutautpnative.ui.screens.mapa

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Hiking
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.rutautpnative.data.routing.CaminataDirecta
import com.example.rutautpnative.ui.components.AppHaptics
import com.example.rutautpnative.ui.components.reducirMovimiento
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

//----Resumen de la guía a pie (CaminataDirectaResumen de iOS 300efc8)----
// Ocupa el lugar de las opciones en micro cuando el destino está a un paso.
@Composable
internal fun CaminataDirectaResumen(caminata: CaminataDirecta) {
    val titulo = L.t("Ve caminando", "Walk there")
    val tiempo = "~" + L.f("{0} min", "{0} min", caminata.minutos.toString())
    val motivo = if (caminata.ningunMicroSirve)
        L.t("Ningún micro te deja más cerca: ir a pie es tu mejor opción.",
            "No bus gets you any closer: walking is your best option.")
    else L.t("Tu mejor opción es ir a pie: está tan cerca que no vale la pena tomar micro.",
        "Your best option is to walk: it's so close a bus isn't worth it.")
    val distancia = L.f("{0} m a pie · sin esperar micro ni pagar pasaje", "{0} m on foot · no waiting, no fare",
        caminata.metrosVisibles.toString())
    val aproximada = L.t("Caminata estimada en línea recta", "Walk estimated in a straight line")
    // TalkBack lo lee como un solo elemento, como el .combine de iOS.
    val lectura = listOfNotNull(titulo, tiempo, motivo, distancia, aproximada.takeIf { caminata.aproximada }).joinToString(". ")
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = lectura },
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(40.dp).background(AcentoInterfaz.copy(alpha = .12f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.DirectionsWalk, null, tint = AcentoInterfaz, modifier = Modifier.size(22.dp))
            }
            Text(titulo, style = HeadlineSm, color = OnSurface, modifier = Modifier.weight(1f))
            Text(tiempo, style = HeadlineSm, color = OnSurface)
        }
        Text(motivo, style = BodyMdMedium, color = AcentoInterfaz)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.Hiking, null, tint = OnSurfaceVariant, modifier = Modifier.size(16.dp))
            Text(distancia, style = BodySm, color = OnSurfaceVariant)
        }
        if (caminata.aproximada) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.Straighten, null, tint = OnSurfaceVariant, modifier = Modifier.size(14.dp))
            Text(aproximada, style = BodyXs, color = OnSurfaceVariant)
        }
    }
}

/// Guiño de la guía a pie: la tarjeta se tambalea como quien camina, igual que
/// los cupones. Quieta con «Quitar animaciones», con TalkBack o con la app en
/// segundo plano (TambaleoCaminata de iOS).
@Composable
internal fun Modifier.tambaleoCaminata(activo: Boolean): Modifier {
    val reducir = reducirMovimiento()
    val lector = remember { AppHaptics.lectorDePantallaActivo() }
    val estado by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    if (!activo || reducir || lector || !estado.isAtLeast(Lifecycle.State.RESUMED)) return this
    val vuelta = rememberInfiniteTransition(label = "tambaleo")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "paso")
    val salto = with(LocalDensity.current) { 2.dp.toPx() }
    return graphicsLayer {
        // Un paso a cada lado por vuelta, con un pequeño salto en cada pisada.
        val angulo = 2 * PI * vuelta.value
        rotationZ = (1.3 * sin(angulo)).toFloat()
        translationY = (-salto * abs(sin(angulo))).toFloat()
        transformOrigin = TransformOrigin(0.5f, 0f)
    }
}
