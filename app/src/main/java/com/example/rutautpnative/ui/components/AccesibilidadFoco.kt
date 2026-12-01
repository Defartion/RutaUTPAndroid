package com.example.rutautpnative.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import kotlinx.coroutines.delay

//----Orden y foco de TalkBack (FocoAccesible de iOS fe6f5c5 y 54543bf)----

/** Un mapa a pantalla completa se lee después de cabeceras y controles: antes
 *  TalkBack recorría micros, paraderos y lugares antes de llegar al botón de
 *  volver o de menú. */
internal fun Modifier.mapaDespuesDeControles(): Modifier = semantics {
    isTraversalGroup = true
    traversalIndex = 1f
}

internal fun Modifier.ordenAccesiblePantalla(): Modifier = semantics { isTraversalGroup = true }

/** Un título accesible al que se puede enviar el foco al aparecer su contenido. */
@Composable
internal fun recordarFocoDeTitulo(clave: Any = Unit): Modifier {
    val foco = remember { FocusRequester() }
    LaunchedEffect(clave) { FocoAccesible.mover(foco) }
    return Modifier.semantics { heading() }.focusRequester(foco).focusable()
}

internal object FocoAccesible {
    /** TalkBack solo enfoca lo que ya está publicado: una vista que aparece en
     *  la misma actualización en que se pide su foco todavía no existe para el
     *  lector. La espera cubre además las transiciones de la app (0,25–0,3 s). */
    const val ESPERA_MS = 350L

    /** Mueve el foco tras la espera; si la vista ya no está, no hace nada. */
    suspend fun mover(foco: FocusRequester) {
        delay(ESPERA_MS)
        if (!AppHaptics.lectorDePantallaActivo()) return
        // La pantalla puede haber sustituido el botón durante la transición.
        try { foco.requestFocus() } catch (_: IllegalStateException) { }
    }
}
