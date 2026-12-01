package com.example.rutautpnative.ui.components

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/// «Quitar animaciones» de Android (Reducir movimiento de iOS): la escala de
/// animación del sistema en 0. Las animaciones decorativas se omiten y las
/// transiciones pasan a un fundido.
@Composable
fun reducirMovimiento(): Boolean {
    if (LocalInspectionMode.current) return false
    val contexto = LocalContext.current
    return remember(contexto) {
        try {
            Settings.Global.getFloat(contexto.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (e: Exception) {
            false
        }
    }
}
