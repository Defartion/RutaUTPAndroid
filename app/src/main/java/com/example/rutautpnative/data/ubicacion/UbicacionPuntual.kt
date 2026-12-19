package com.example.rutautpnative.data.ubicacion

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

//----Lectura puntual, reciente y precisa (UbicacionPuntual de iOS)----
// Para marcar el punto de subida solo vale una lectura de los últimos 30 s y
// con 100 m de precisión o mejor: una lectura aproximada no dice dónde subió
// la persona. Con solo la ubicación aproximada de Android no se marca nada.
object UbicacionPuntual {
    const val ANTIGUEDAD_MAXIMA_MS = 30_000L
    const val PRECISION_MAXIMA_M = 100f

    /** La persona concedió la ubicación precisa (no solo la aproximada). */
    fun precisaConcedida(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    internal fun valida(lectura: Location, ahoraNanos: Long = SystemClock.elapsedRealtimeNanos()): Boolean {
        val edadMs = (ahoraNanos - lectura.elapsedRealtimeNanos) / 1_000_000
        return lectura.hasAccuracy() && lectura.accuracy <= PRECISION_MAXIMA_M && edadMs in 0..ANTIGUEDAD_MAXIMA_MS
    }

    /** Lectura que el teléfono ya tiene; no enciende el GPS. */
    suspend fun reciente(ctx: Context): LatLng? {
        if (!precisaConcedida(ctx)) return null
        val lectura = try {
            esperar(LocationServices.getFusedLocationProviderClient(ctx).lastLocation)
        } catch (_: SecurityException) { null }
        return lectura?.takeIf { valida(it) }?.let { LatLng(it.latitude, it.longitude) }
    }

    /** La reciente o, si no hay, una nueva que llegue antes de [timeoutMs]. */
    suspend fun obtener(ctx: Context, timeoutMs: Long): LatLng? {
        reciente(ctx)?.let { return it }
        if (!precisaConcedida(ctx)) return null
        val cancelacion = CancellationTokenSource()
        return try {
            withTimeoutOrNull(timeoutMs) {
                esperar(LocationServices.getFusedLocationProviderClient(ctx)
                    .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancelacion.token))
            }?.takeIf { valida(it) }?.let { LatLng(it.latitude, it.longitude) }
        } catch (_: SecurityException) {
            null
        } finally {
            cancelacion.cancel()
        }
    }

    /** Lectura con su hora y precisión, también con la ubicación aproximada
     *  (UbicacionPuntual.obtener de iOS con precisionMaxima). */
    suspend fun lectura(ctx: Context, timeoutMs: Long = 12_000, antiguedadMs: Long = 45_000, precisionM: Float = 50f, soloCache: Boolean = false): Location? {
        val fina = precisaConcedida(ctx)
        val gruesa = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fina && !gruesa) return null
        fun sirve(l: Location?) = l != null && l.hasAccuracy() && l.accuracy <= precisionM &&
            (SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos) / 1_000_000 in 0..antiguedadMs
        val cliente = LocationServices.getFusedLocationProviderClient(ctx)
        val cancelacion = CancellationTokenSource()
        return try {
            val reciente = esperar(cliente.lastLocation).takeIf { sirve(it) }
            if (reciente != null || soloCache) return reciente
            withTimeoutOrNull(timeoutMs) {
                esperar(cliente.getCurrentLocation(if (fina) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancelacion.token))
            }?.takeIf { sirve(it) }
        } catch (_: SecurityException) {
            null
        } finally {
            cancelacion.cancel()
        }
    }

    internal fun vigente(l: Location, antiguedadMs: Long, precisionM: Float): Boolean =
        l.hasAccuracy() && l.accuracy <= precisionM && (SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos) / 1_000_000 in 0..antiguedadMs

    private suspend fun esperar(tarea: Task<Location?>): Location? = suspendCancellableCoroutine { cont ->
        tarea.addOnSuccessListener { if (cont.isActive) cont.resume(it) }
            .addOnFailureListener { if (cont.isActive) cont.resume(null) }
            .addOnCanceledListener { if (cont.isActive) cont.resume(null) }
    }
}
