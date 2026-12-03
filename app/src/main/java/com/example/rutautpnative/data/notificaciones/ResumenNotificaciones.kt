package com.example.rutautpnative.data.notificaciones

import android.content.Context
import com.example.rutautpnative.data.PreferenciasPerfilStore
import com.example.rutautpnative.ui.idioma.L
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Estado de los avisos en una línea para la fila de Ajustes
 *  (NotificacionesService.resumen de iOS). */
fun NotificacionesService.resumen(ctx: Context, ahora: Instant = Instant.now()): String {
    if (datosInvalidos) return L.t("Revisa tus ajustes", "Check your settings")
    if (!PreferenciasPerfilStore.notificaciones) return L.t("Desactivadas", "Disabled")
    if (!permitido(ctx)) return L.t("Bloqueadas por Android", "Blocked by Android")
    val zona = ZoneId.systemDefault()
    configuracion.pausaHasta?.takeIf { it > ahora.toEpochMilli() }?.let { fin ->
        return L.f("Pausadas hasta {0}", "Paused until {0}", fechaTexto(fin))
    }
    if (!configuracion.permite(ahora, zona)) return L.t("Horario de silencio", "Quiet hours")
    if (configuracion.recordatorio == null) {
        if (configuracion.diariosActivos && programadas > 0) return L.t("Activas", "Active")
        if (PushRutasService.activadas && PushRutasService.registroConfirmado) return L.t("Registro remoto confirmado", "Remote registration confirmed")
        return L.t("Sin recordatorios", "No reminders")
    }
    if (error != null) return L.t("Revisa la programación", "Check the schedule")
    return if (programadas > 0) L.t("Activas", "Active") else L.t("Sin fechas programadas", "No scheduled dates")
}

/** Fecha y hora breves en el idioma de la app. */
fun fechaTexto(epochMs: Long): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(Locale.forLanguageTag(L.codigo))
        .format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
