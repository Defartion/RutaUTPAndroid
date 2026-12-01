package com.example.rutautpnative.data

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import com.example.rutautpnative.data.negocios.CuponesStore
import com.example.rutautpnative.data.negocios.NegociosService
import com.example.rutautpnative.data.senias.SeniasPrefs
import com.example.rutautpnative.data.tracking.BoardingPlaceStore
import com.example.rutautpnative.model.LineaGuardadaRef
import com.example.rutautpnative.model.LugarGuardado
import com.example.rutautpnative.ui.idioma.L
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*
import java.io.File
import java.util.UUID

//----Respaldos manuales de los datos del usuario (RespaldoDatos.swift de iOS 2623a83)----
// Las copias viven en files/recuperacion, junto a las que crean las secciones
// antes de restablecer datos ilegibles (RecuperacionPreferencias), con su mismo
// formato JSON: version, fecha y valores. Las copias de esta pantalla añaden
// tipo y claves; las copias de sección (grupo) también se leen.
//
// Solo se restauran claves del catálogo y con el tipo esperado: un archivo
// importado no puede escribir otras preferencias (credenciales de conexión,
// tarjetas, ajustes de depuración…). Antes de restaurar se guarda una copia
// automática de los valores que se van a sustituir, de modo que la
// restauración se puede deshacer. Inventario de claves: PERSISTENCIA.md.
object RespaldoDatos {

    enum class Categoria {
        LUGARES, LINEAS, ACCESOS, CUPONES, SUBIDAS, CONTACTO, DATOS_PERSONALES, PREFERENCIAS;

        val titulo: String
            get() = when (this) {
                LUGARES -> L.t("Lugares guardados", "Saved places")
                LINEAS -> L.t("Líneas guardadas", "Saved lines")
                ACCESOS -> L.t("Accesos de Seguridad", "Safety shortcuts")
                CUPONES -> L.t("Cupones guardados", "Saved coupons")
                SUBIDAS -> L.t("Lugares de subida", "Boarding spots")
                CONTACTO -> L.t("Contacto de emergencia", "Emergency contact")
                DATOS_PERSONALES -> L.t("Datos personales", "Personal details")
                PREFERENCIAS -> L.t("Preferencias", "Preferences")
            }
    }

    enum class TipoValor { LISTA_JSON, TEXTO, BOOLEANO }

    data class ClaveRespaldo(val clave: String, val tipo: TipoValor, val categoria: Categoria)

    /// Claves que se respaldan y las únicas que se pueden restaurar. No incluye
    /// fotos, tarjetas, monedero, notificaciones (dependen de permisos), la
    /// conexión de transporte ni la empresa, la sede o el modo Buses UTP.
    val catalogo: List<ClaveRespaldo> = listOf(
        ClaveRespaldo("lugares_json", TipoValor.LISTA_JSON, Categoria.LUGARES),
        ClaveRespaldo("lineas_json", TipoValor.LISTA_JSON, Categoria.LINEAS),
        ClaveRespaldo("elegidos", TipoValor.LISTA_JSON, Categoria.ACCESOS),
        ClaveRespaldo("orden", TipoValor.LISTA_JSON, Categoria.ACCESOS),
        ClaveRespaldo("cupones_ids", TipoValor.TEXTO, Categoria.CUPONES),
        ClaveRespaldo(BoardingPlaceStore.LLAVE, TipoValor.LISTA_JSON, Categoria.SUBIDAS),
        ClaveRespaldo("emergencia_nombre", TipoValor.TEXTO, Categoria.CONTACTO),
        ClaveRespaldo("emergencia_parentesco", TipoValor.TEXTO, Categoria.CONTACTO),
        ClaveRespaldo("emergencia_numero", TipoValor.TEXTO, Categoria.CONTACTO),
        ClaveRespaldo("emergencia_numeroAlternativo", TipoValor.TEXTO, Categoria.CONTACTO),
        // Contactos 2 y 3 (beacb63 de iOS).
        *ContactosEmergenciaStore.clavesAdicionales.map { ClaveRespaldo(it, TipoValor.TEXTO, Categoria.CONTACTO) }.toTypedArray(),
        ClaveRespaldo("perfil_telefono", TipoValor.TEXTO, Categoria.DATOS_PERSONALES),
        ClaveRespaldo("perfil_correoPersonal", TipoValor.TEXTO, Categoria.DATOS_PERSONALES),
        ClaveRespaldo("idioma_codigo", TipoValor.TEXTO, Categoria.PREFERENCIAS),
        ClaveRespaldo("isDarkMode", TipoValor.BOOLEANO, Categoria.PREFERENCIAS),
        ClaveRespaldo("senias_modo_activado", TipoValor.BOOLEANO, Categoria.PREFERENCIAS),
        ClaveRespaldo("perfil_compartirUbicacion", TipoValor.BOOLEANO, Categoria.PREFERENCIAS)
    )
    private val porClave = catalogo.associateBy { it.clave }

    /// Las copias son pequeñas; un archivo mayor no es un respaldo de la app.
    const val LIMITE_BYTES = 2_000_000L
    private const val CARPETA = "recuperacion"

    //----Contenido validado----

    sealed class Valor {
        data class Texto(val valor: String) : Valor()
        data class Booleano(val valor: Boolean) : Valor()
        /// Solo en copias automáticas: la clave no tenía valor antes de restaurar.
        object Ausente : Valor()
    }

    sealed class TipoCopia {
        object Manual : TipoCopia()
        object Automatica : TipoCopia()
        object Importada : TipoCopia()
        /// Copia previa a restablecer una sección (lugares, lineas, monedero…).
        data class Seccion(val nombre: String) : TipoCopia()
    }

    data class Contenido(val tipo: TipoCopia, val fechaMs: Long?, val entradas: Map<String, Valor>, val ignoradas: Int) {
        val titulo: String get() = titulo(tipo)
        val categorias: List<Categoria>
            get() {
                val presentes = entradas.keys.mapNotNull { porClave[it]?.categoria }.toSet()
                return Categoria.entries.filter { it in presentes }
            }

        fun claves(de: Set<Categoria>): List<String> = entradas.keys.filter { porClave[it]?.categoria in de }.sorted()

        /// Texto breve de lo que guarda una categoría, p. ej. «3 lugares».
        fun resumen(categoria: Categoria): String {
            fun lista(clave: String): Int? = when (val v = entradas[clave]) {
                is Valor.Texto -> if (clave == "cupones_ids") v.valor.split(",").count { it.isNotBlank() } else contarLista(v.valor)
                else -> null
            }
            fun cantidad(n: Int, uno: String, varios: String) = if (n == 1) uno else varios
            val quitar = L.t("Se quitará", "Will be removed")
            return when (categoria) {
                Categoria.LUGARES -> lista("lugares_json")?.let { cantidad(it, L.t("1 lugar", "1 place"), L.f("{0} lugares", "{0} places", (it).toString())) } ?: quitar
                Categoria.LINEAS -> lista("lineas_json")?.let { cantidad(it, L.t("1 línea", "1 line"), L.f("{0} líneas", "{0} lines", (it).toString())) } ?: quitar
                Categoria.ACCESOS -> (lista("elegidos") ?: lista("orden"))?.let { cantidad(it, L.t("1 acceso", "1 shortcut"), L.f("{0} accesos", "{0} shortcuts", (it).toString())) } ?: quitar
                Categoria.CUPONES -> lista("cupones_ids")?.let { cantidad(it, L.t("1 cupón", "1 coupon"), L.f("{0} cupones", "{0} coupons", (it).toString())) } ?: quitar
                Categoria.SUBIDAS -> lista(BoardingPlaceStore.LLAVE)?.let {
                    cantidad(it, L.t("1 lugar de subida", "1 boarding spot"), L.f("{0} lugares de subida", "{0} boarding spots", (it).toString()))
                } ?: quitar
                Categoria.CONTACTO -> {
                    val nombre = (entradas["emergencia_nombre"] as? Valor.Texto)?.valor?.trim().orEmpty()
                    if (nombre.isNotEmpty()) nombre
                    else if (listOf("emergencia_numero", "emergencia_numeroAlternativo").any { (entradas[it] as? Valor.Texto)?.valor?.isNotEmpty() == true })
                        L.t("Configurado", "Set up") else L.t("Sin datos", "No data")
                }
                Categoria.DATOS_PERSONALES -> cantidad(listOf("perfil_telefono", "perfil_correoPersonal").count { entradas[it] != null }, L.t("1 campo", "1 field"), L.f("{0} campos", "{0} fields", (listOf("perfil_telefono", "perfil_correoPersonal").count { entradas[it] != null }).toString()))
                Categoria.PREFERENCIAS -> listOf(
                    "idioma_codigo" to L.t("Idioma", "Language"), "isDarkMode" to L.t("Tema", "Theme"),
                    "senias_modo_activado" to L.t("Modo Señas", "Sign Language Mode"), "perfil_compartirUbicacion" to L.t("Ubicación", "Location")
                ).filter { entradas[it.first] != null }.joinToString(", ") { it.second }
            }
        }
    }

    sealed class Fallo(mensaje: String) : Exception(mensaje) {
        class ArchivoGrande : Fallo("grande")
        class FormatoNoValido : Fallo("formato")
        class SinDatos : Fallo("vacio")
    }

    fun mensaje(error: Throwable): String = when (error) {
        is Fallo.ArchivoGrande -> L.t("El archivo es demasiado grande para ser un respaldo de RutaUTP.", "The file is too large to be a RutaUTP backup.")
        is Fallo.FormatoNoValido -> L.t("El archivo no es un respaldo de RutaUTP o está dañado.", "The file isn't a RutaUTP backup or is damaged.")
        is Fallo.SinDatos -> L.t("No hay datos que guardar o restaurar.", "There's no data to save or restore.")
        else -> L.t("No se pudo completar la operación. Revisa el espacio disponible.", "The operation couldn't be completed. Check available storage.")
    }

    fun titulo(tipo: TipoCopia): String = when (tipo) {
        TipoCopia.Manual -> L.t("Respaldo manual", "Manual backup")
        TipoCopia.Automatica -> L.t("Copia previa a restaurar", "Copy before restoring")
        TipoCopia.Importada -> L.t("Respaldo importado", "Imported backup")
        is TipoCopia.Seccion -> when (tipo.nombre) {
            "lugares" -> L.t("Lugares antes de restablecer", "Places before reset")
            "lineas" -> L.t("Líneas antes de reiniciar", "Lines before reset")
            "monedero" -> L.t("Monedero antes de restablecer", "Wallet before reset")
            "notificaciones" -> L.t("Notificaciones antes de restablecer", "Notifications before reset")
            else -> L.t("Copia antes de reiniciar una sección", "Copy before resetting a section")
        }
    }

    //----Carpeta----

    fun carpeta(context: Context): File = File(context.filesDir, CARPETA).apply { check(mkdirs() || isDirectory) }

    //----Crear----

    /// Guarda los valores actuales del catálogo.
    suspend fun crearManual(context: Context): File {
        val valores = leerActuales(context)
        if (valores.isEmpty()) throw Fallo.SinDatos()
        return escribirCopia(context, "manual", valores.keys.toList(), valores)
    }

    /// Valores actuales de los almacenes, con el formato del catálogo.
    internal suspend fun leerActuales(context: Context): Map<String, Valor> {
        val json = Json { encodeDefaults = true }
        val valores = linkedMapOf<String, Valor>()
        valores["lugares_json"] = Valor.Texto(json.encodeToString(LugaresStore.cargar()))
        valores["lineas_json"] = Valor.Texto(json.encodeToString(LineasGuardadasStore.cargar()))
        SeguridadTilesStore.leerElegidos()?.let { valores["elegidos"] = Valor.Texto(json.encodeToString(it)) }
        valores["orden"] = Valor.Texto(json.encodeToString(SeguridadTilesStore.leerOrden()))
        valores["cupones_ids"] = Valor.Texto(CuponesStore.idsGuardados().sorted().joinToString(","))
        context.getSharedPreferences("rutautp.tracking", Context.MODE_PRIVATE).getString(BoardingPlaceStore.LLAVE, null)
            ?.let { valores[BoardingPlaceStore.LLAVE] = Valor.Texto(it) }
        valores["emergencia_nombre"] = Valor.Texto(PreferenciasPerfilStore.emergenciaNombre)
        valores["emergencia_parentesco"] = Valor.Texto(PreferenciasPerfilStore.emergenciaParentesco)
        valores["emergencia_numero"] = Valor.Texto(PreferenciasPerfilStore.emergenciaNumero)
        valores["emergencia_numeroAlternativo"] = Valor.Texto(PreferenciasPerfilStore.emergenciaAlternativo)
        for (ranura in 1 until ContactosEmergenciaStore.MAXIMO) {
            val c = ContactosEmergenciaStore.campos(ranura)
            listOf("emergencia_nombre" to c.nombre, "emergencia_parentesco" to c.parentesco,
                "emergencia_numero" to c.numero, "emergencia_numeroAlternativo" to c.alternativo).forEach { (base, valor) ->
                valores[ContactosEmergenciaStore.clave(base, ranura)] = Valor.Texto(valor)
            }
        }
        valores["perfil_telefono"] = Valor.Texto(PreferenciasPerfilStore.telefono)
        valores["perfil_correoPersonal"] = Valor.Texto(PreferenciasPerfilStore.correoPersonal)
        valores["idioma_codigo"] = Valor.Texto(L.codigo)
        valores["isDarkMode"] = Valor.Booleano(TemaStore.observarOscuro().first())
        valores["senias_modo_activado"] = Valor.Booleano(SeniasPrefs.estaActivo())
        valores["perfil_compartirUbicacion"] = Valor.Booleano(PreferenciasPerfilStore.compartirUbicacion)
        return valores
    }

    /// `claves` puede incluir claves sin valor: la copia las registra como nulas.
    private fun escribirCopia(context: Context, tipo: String, claves: List<String>, valores: Map<String, Valor>): File {
        val datos = buildJsonObject {
            put("version", 1); put("tipo", tipo); put("fecha", System.currentTimeMillis())
            putJsonArray("claves") { claves.forEach { add(it) } }
            putJsonObject("valores") {
                claves.forEach { clave ->
                    when (val v = valores[clave]) {
                        is Valor.Texto -> put(clave, v.valor)
                        is Valor.Booleano -> put(clave, v.valor)
                        else -> put(clave, JsonNull)
                    }
                }
            }
        }.toString().toByteArray()
        val archivo = File(carpeta(context), "$tipo-${UUID.randomUUID()}.json")
        escribirAtomico(archivo, datos)
        return archivo
    }

    private fun escribirAtomico(archivo: File, datos: ByteArray) {
        val atomic = AtomicFile(archivo)
        val stream = atomic.startWrite()
        try { stream.write(datos); atomic.finishWrite(stream) } catch (e: Exception) { atomic.failWrite(stream); throw e }
    }

    //----Leer----

    /// No modifica archivos ni preferencias.
    fun leer(archivo: File): Contenido {
        if (archivo.length() > LIMITE_BYTES) throw Fallo.ArchivoGrande()
        return interpretar(archivo.readBytes(), archivo.name, archivo.lastModified())
    }

    fun interpretar(datos: ByteArray, nombre: String, fechaArchivo: Long?): Contenido {
        if (datos.size > LIMITE_BYTES) throw Fallo.ArchivoGrande()
        val raiz = runCatching { Json.parseToJsonElement(datos.decodeToString()).jsonObject }.getOrNull() ?: throw Fallo.FormatoNoValido()
        val version = raiz["version"]?.jsonPrimitive?.intOrNull
        if (version != null && version != 1) throw Fallo.FormatoNoValido()
        val valores = raiz["valores"] as? JsonObject ?: throw Fallo.FormatoNoValido()
        // Las copias de sección guardan todas sus claves en `valores`.
        val claves = (raiz["claves"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: valores.keys.toList()
        val tipo = tipoCopia(nombre, raiz["tipo"]?.jsonPrimitive?.contentOrNull, raiz["grupo"]?.jsonPrimitive?.contentOrNull)
        val entradas = linkedMapOf<String, Valor>()
        var ignoradas = 0
        for (clave in claves) {
            val definicion = porClave[clave] ?: run { ignoradas++; null } ?: continue
            val original = valores[clave]
            if (original == null || original is JsonNull) {
                if (tipo == TipoCopia.Automatica) entradas[clave] = Valor.Ausente
                continue
            }
            val valor = validar(original, definicion.tipo) ?: run { ignoradas++; null } ?: continue
            entradas[clave] = valor
        }
        return Contenido(tipo, raiz["fecha"]?.jsonPrimitive?.longOrNull ?: fechaArchivo, entradas, ignoradas)
    }

    /// El prefijo del archivo manda sobre el contenido: una copia importada
    /// sigue siéndolo aunque dentro diga que era automática.
    private fun tipoCopia(nombre: String, declarado: String?, grupo: String?): TipoCopia =
        when (nombre.substringBefore("-")) {
            "importada" -> TipoCopia.Importada
            "manual" -> TipoCopia.Manual
            "automatica" -> TipoCopia.Automatica
            else -> when (declarado) {
                "manual" -> TipoCopia.Manual
                "automatica" -> TipoCopia.Automatica
                else -> TipoCopia.Seccion(grupo ?: nombre.substringBefore("-"))
            }
        }

    private fun validar(valor: JsonElement, tipo: TipoValor): Valor? {
        val primitivo = valor as? JsonPrimitive ?: return null
        return when (tipo) {
            TipoValor.LISTA_JSON -> primitivo.takeIf { it.isString }?.content?.takeIf { contarLista(it) != null }?.let { Valor.Texto(it) }
            TipoValor.TEXTO -> primitivo.takeIf { it.isString && it.content.length <= 4_000 }?.let { Valor.Texto(it.content) }
            TipoValor.BOOLEANO -> primitivo.takeIf { !it.isString }?.booleanOrNull?.let { Valor.Booleano(it) }
        }
    }

    /// Elementos de una lista JSON; null si no lo es.
    fun contarLista(texto: String): Int? = runCatching { (Json.parseToJsonElement(texto) as? JsonArray)?.size }.getOrNull()

    //----Restaurar----

    /// Restaura las categorías elegidas y devuelve la copia automática previa.
    /// Si la copia previa falla, no se toca ningún valor actual.
    suspend fun restaurar(context: Context, contenido: Contenido, categorias: Set<Categoria>): File {
        val claves = contenido.claves(categorias)
        if (claves.isEmpty()) throw Fallo.SinDatos()
        val actuales = leerActuales(context)
        val previa = escribirCopia(context, "automatica", claves, actuales)
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        fun texto(clave: String) = (contenido.entradas[clave] as? Valor.Texto)?.valor
        fun booleano(clave: String) = (contenido.entradas[clave] as? Valor.Booleano)?.valor
        val restaurar = claves.toSet()

        if ("lugares_json" in restaurar) texto("lugares_json")?.let { LugaresStore.guardar(json.decodeFromString<List<LugarGuardado>>(it)) }
        if ("lineas_json" in restaurar) texto("lineas_json")?.let { LineasGuardadasStore.guardar(json.decodeFromString<List<LineaGuardadaRef>>(it)) }
        if ("elegidos" in restaurar) texto("elegidos")?.let { SeguridadTilesStore.guardarElegidos(json.decodeFromString<List<String>>(it)) }
        if ("orden" in restaurar) texto("orden")?.let { SeguridadTilesStore.guardarOrden(json.decodeFromString<List<String>>(it)) }
        if ("cupones_ids" in restaurar) {
            val deseados = texto("cupones_ids").orEmpty().split(",").filter { it.isNotBlank() }.toSet()
            val actualesIds = CuponesStore.idsGuardados()
            // Solo se alterna lo que cambia; los IDs que ya no existen en el catálogo se omiten.
            val catalogo = NegociosService.todos().associateBy { it.id }
            (deseados - actualesIds + (actualesIds - deseados)).forEach { id -> catalogo[id]?.let { CuponesStore.alternarCupon(it) } }
        }
        if (BoardingPlaceStore.LLAVE in restaurar) {
            val prefs = context.getSharedPreferences("rutautp.tracking", Context.MODE_PRIVATE).edit()
            texto(BoardingPlaceStore.LLAVE)?.let { prefs.putString(BoardingPlaceStore.LLAVE, it) } ?: prefs.remove(BoardingPlaceStore.LLAVE)
            prefs.apply()
        }
        for (ranura in 1 until ContactosEmergenciaStore.MAXIMO) {
            fun clave(base: String) = ContactosEmergenciaStore.clave(base, ranura)
            val actual = ContactosEmergenciaStore.campos(ranura)
            fun valor(base: String, conservado: String) = texto(clave(base)) ?: conservado.takeIf { clave(base) !in restaurar }.orEmpty()
            if (listOf("emergencia_nombre", "emergencia_parentesco", "emergencia_numero", "emergencia_numeroAlternativo").any { clave(it) in restaurar }) {
                ContactosEmergenciaStore.guardar(ranura, ContactosEmergenciaStore.Campos(
                    valor("emergencia_nombre", actual.nombre), valor("emergencia_parentesco", actual.parentesco),
                    valor("emergencia_numero", actual.numero), valor("emergencia_numeroAlternativo", actual.alternativo)))
            }
        }
        if (restaurar.any { it in listOf("emergencia_nombre", "emergencia_parentesco", "emergencia_numero", "emergencia_numeroAlternativo") }) {
            PreferenciasPerfilStore.establecerEmergencia(
                texto("emergencia_nombre") ?: PreferenciasPerfilStore.emergenciaNombre.takeIf { "emergencia_nombre" !in restaurar }.orEmpty(),
                texto("emergencia_parentesco") ?: PreferenciasPerfilStore.emergenciaParentesco.takeIf { "emergencia_parentesco" !in restaurar }.orEmpty(),
                texto("emergencia_numero") ?: PreferenciasPerfilStore.emergenciaNumero.takeIf { "emergencia_numero" !in restaurar }.orEmpty(),
                texto("emergencia_numeroAlternativo") ?: PreferenciasPerfilStore.emergenciaAlternativo.takeIf { "emergencia_numeroAlternativo" !in restaurar }.orEmpty()
            )
        }
        if ("perfil_telefono" in restaurar) texto("perfil_telefono")?.let { PreferenciasPerfilStore.establecerTelefono(it) }
        if ("perfil_correoPersonal" in restaurar) texto("perfil_correoPersonal")?.let { PreferenciasPerfilStore.establecerCorreoPersonal(it) }
        if ("idioma_codigo" in restaurar) texto("idioma_codigo")?.takeIf { c -> L.idiomas.any { it.codigo == c } }?.let { L.establecer(it) }
        if ("isDarkMode" in restaurar) booleano("isDarkMode")?.let { TemaStore.establecerOscuro(it) }
        if ("senias_modo_activado" in restaurar) booleano("senias_modo_activado")?.let { SeniasPrefs.establecerActivo(it) }
        if ("perfil_compartirUbicacion" in restaurar) booleano("perfil_compartirUbicacion")?.let { PreferenciasPerfilStore.establecerCompartirUbicacion(it) }
        return previa
    }

    //----Importar y eliminar----

    /// Copia un respaldo elegido en Archivos a la carpeta de la app.
    fun importar(context: Context, origen: Uri): File {
        val datos = context.contentResolver.openInputStream(origen)?.use { entrada ->
            val buffer = java.io.ByteArrayOutputStream()
            val bloque = ByteArray(16_384)
            while (true) {
                val leidos = entrada.read(bloque)
                if (leidos < 0) break
                buffer.write(bloque, 0, leidos)
                if (buffer.size() > LIMITE_BYTES) throw Fallo.ArchivoGrande()
            }
            buffer.toByteArray()
        } ?: throw Fallo.FormatoNoValido()
        val contenido = interpretar(datos, "importada", null)
        if (contenido.entradas.isEmpty()) throw Fallo.SinDatos()
        val destino = File(carpeta(context), "importada-${UUID.randomUUID()}.json")
        escribirAtomico(destino, datos)
        return destino
    }

    /// Solo borra archivos de la carpeta de respaldos.
    fun eliminar(context: Context, archivo: File) {
        val directorio = carpeta(context).canonicalFile
        if (archivo.canonicalFile.parentFile != directorio) throw Fallo.FormatoNoValido()
        if (!archivo.delete()) throw java.io.IOException("No se pudo eliminar")
    }
}
