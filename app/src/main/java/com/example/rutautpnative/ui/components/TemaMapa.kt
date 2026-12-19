package com.example.rutautpnative.ui.components

import androidx.compose.runtime.Composable
import com.example.rutautpnative.data.TemaStore
import com.google.android.gms.maps.model.MapColorScheme
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.MapEffect
import com.google.maps.android.compose.MapsComposeExperimentalApi

/** Sigue el interruptor de la app, también si Android usa el tema opuesto. */
@OptIn(MapsComposeExperimentalApi::class)
@Composable
@GoogleMapComposable
internal fun TemaMapa() {
    val oscuro = TemaStore.oscuroActual
    MapEffect(oscuro) { mapa ->
        mapa.mapColorScheme = if (oscuro) MapColorScheme.DARK else MapColorScheme.LIGHT
    }
}
