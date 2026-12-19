package com.example.rutautpnative.ui.components

import com.google.android.gms.maps.CameraUpdate
import com.google.maps.android.compose.CameraPositionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Maps Compose 4.3.3 llama a stopAnimation en el finally de animate.
 * Con Main.immediate ese finally puede ejecutarse dentro de onCancel del
 * propio SDK al hacer zoom. Main encola la continuación para que Google
 * Maps termine el callback primero. La cancelación sigue llegando al llamador.
 */
internal suspend fun CameraPositionState.animarCamara(
    destino: CameraUpdate,
    duracionMs: Int = Int.MAX_VALUE
) = withContext(Dispatchers.Main) {
    animate(destino, duracionMs)
}
