package com.example.rutautpnative.data.imagenes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.InputStream

/**
 * Decodifica una imagen sin cargarla a tamaño completo: primero lee solo sus
 * medidas y luego la decodifica con el mayor `inSampleSize` (potencia de 2) que
 * deja el lado más largo en `maxLado` píxeles o más. Una foto de 4000×3000 pasa
 * de ~48 MB en memoria a ~3 MB.
 *
 * `abrir` se llama dos veces (medidas y decodificación); debe devolver un flujo
 * nuevo cada vez. Devuelve null si la imagen no se puede leer.
 */
fun decodificarReducida(maxLado: Int, abrir: () -> InputStream?): Bitmap? {
    val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    abrir()?.use { BitmapFactory.decodeStream(it, null, medidas) } ?: return null
    if (medidas.outWidth <= 0 || medidas.outHeight <= 0) return null
    var muestra = 1
    while (maxOf(medidas.outWidth, medidas.outHeight) / (muestra * 2) >= maxLado) muestra *= 2
    val opciones = BitmapFactory.Options().apply { inSampleSize = muestra }
    return abrir()?.use { BitmapFactory.decodeStream(it, null, opciones) }
}

/** Fotos de la comunidad ya decodificadas, para no leerlas de nuevo al volver a la lista. */
object CacheFotosComunidad {
    /** La mayoría de fotos (960 px) ocupa ~2,7 MB; la más grande, reducida, ~11 MB. */
    private val cache = object : LruCache<String, Bitmap>(
        minOf(32L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    fun obtener(asset: String): Bitmap? = cache.get(asset)
    fun guardar(asset: String, bitmap: Bitmap) { cache.put(asset, bitmap) }
}
