package com.example.rutautpnative.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.rutautpnative.ui.idioma.L
import com.google.android.gms.maps.model.LatLng
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

//----Reporte de seguridad estructurado (ReporteSeguridad de iOS a6e75ab)----
// Qué pasó, qué se llevaron, dónde y cuándo. Antes la alerta solo ofrecía
// frases rápidas que rellenaban la descripción y obligaba a escribir aunque la
// persona acabara de sufrir un robo. Ahora basta con elegir qué pasó; el resto
// es opcional y decide los pasos que se sugieren al terminar.

enum class IncidenteSeguridad(val icono: ImageVector) {
    ROBO(Icons.Filled.ShoppingBag),
    ACOSO(Icons.Filled.PanTool),
    SOSPECHOSO(Icons.Filled.Visibility),
    AGRESION(Icons.Filled.Warning),
    ZONA_INSEGURA(Icons.Filled.DarkMode),
    OTRO(Icons.Filled.MoreHoriz);

    val titulo: String get() = when (this) {
        ROBO -> L.t("Robo o arrebato", "Theft or snatching")
        ACOSO -> L.t("Acoso", "Harassment")
        SOSPECHOSO -> L.t("Persona sospechosa", "Suspicious person")
        AGRESION -> L.t("Agresión o pelea", "Assault or fight")
        ZONA_INSEGURA -> L.t("Zona oscura o insegura", "Dark or unsafe area")
        OTRO -> L.t("Otro peligro", "Other danger")
    }

    val detalle: String get() = when (this) {
        ROBO -> L.t("Te quitaron algo o lo intentaron", "Someone took something from you or tried to")
        ACOSO -> L.t("Comentarios, tocamientos o te siguieron", "Comments, groping or being followed")
        SOSPECHOSO -> L.t("Alguien vigila o sigue a la gente", "Someone is watching or following people")
        AGRESION -> L.t("Golpes, amenazas o violencia", "Blows, threats or violence")
        ZONA_INSEGURA -> L.t("Paradero sin luz o calle peligrosa", "Unlit stop or dangerous street")
        OTRO -> L.t("Algo que pone en riesgo a otros", "Something that puts others at risk")
    }

    /** Ejemplo del campo de descripción para este incidente. */
    val placeholder: String get() = when (this) {
        ROBO -> L.t("Ej. Dos personas en moto me arrancharon el celular y huyeron hacia la avenida…",
            "e.g. Two people on a motorbike snatched my phone and fled towards the avenue…")
        ACOSO -> L.t("Ej. Una persona me siguió desde el paradero y me hizo comentarios…",
            "e.g. Someone followed me from the stop and made comments…")
        SOSPECHOSO -> L.t("Ej. Alguien lleva rato mirando los celulares de la gente en el paradero…",
            "e.g. Someone has been watching people's phones at the stop for a while…")
        AGRESION -> L.t("Ej. Hubo una pelea dentro del micro y golpearon a un pasajero…",
            "e.g. There was a fight on the bus and a passenger was hit…")
        ZONA_INSEGURA -> L.t("Ej. El paradero no tiene luz y de noche queda vacío…",
            "e.g. The stop has no lights and is empty at night…")
        OTRO -> L.t("¿Qué sucede?", "What's happening?")
    }

    /** Qué conviene contar con palabras propias. */
    val guiaDescripcion: String get() = when (this) {
        ROBO, ACOSO, SOSPECHOSO, AGRESION -> L.t("Si puedes, describe a la persona (ropa, rasgos) y hacia dónde se fue.",
            "If you can, describe the person (clothes, features) and where they went.")
        ZONA_INSEGURA -> L.t("Cuenta qué hace inseguro el lugar y a qué hora lo notaste.",
            "Explain what makes the place unsafe and when you noticed it.")
        OTRO -> L.t("Cuenta qué pasa para que otros estudiantes puedan evitarlo.",
            "Explain what's happening so other students can avoid it.")
    }
}

/** Solo se pregunta en un robo; decide qué bloqueos se sugieren después. */
enum class ObjetoRobado(val icono: ImageVector) {
    CELULAR(Icons.Filled.PhoneAndroid),
    BILLETERA(Icons.Filled.Payments),
    TARJETAS(Icons.Filled.CreditCard),
    MOCHILA(Icons.Filled.Backpack),
    LAPTOP(Icons.Filled.Laptop),
    DOCUMENTOS(Icons.Filled.Badge),
    OTRO(Icons.Filled.MoreHoriz);

    val titulo: String get() = when (this) {
        CELULAR -> L.t("Celular", "Phone")
        BILLETERA -> L.t("Billetera o dinero", "Wallet or cash")
        TARJETAS -> L.t("Tarjetas", "Cards")
        MOCHILA -> L.t("Mochila o bolso", "Backpack or bag")
        LAPTOP -> L.t("Laptop o tablet", "Laptop or tablet")
        DOCUMENTOS -> L.t("DNI o carné", "ID or student card")
        OTRO -> L.t("Otra cosa", "Something else")
    }
}

/** Dónde ocurrió respecto del viaje. */
enum class LugarIncidente(val icono: ImageVector) {
    PARADERO(Icons.Filled.Place),
    MICRO(Icons.Filled.DirectionsBus),
    CALLE(Icons.Filled.DirectionsWalk);

    val titulo: String get() = when (this) {
        PARADERO -> L.t("En el paradero", "At the stop")
        MICRO -> L.t("Dentro del micro", "On the bus")
        CALLE -> L.t("En la calle", "On the street")
    }
}

/** Cuándo ocurrió. Valores relativos: quien reporta rara vez sabe la hora exacta. */
enum class MomentoIncidente {
    AHORA, MENOS_DE_UNA_HORA, HOY, OTRO_DIA;

    val titulo: String get() = when (this) {
        AHORA -> L.t("Ahora mismo", "Right now")
        MENOS_DE_UNA_HORA -> L.t("Hace menos de una hora", "Less than an hour ago")
        HOY -> L.t("Hoy, más temprano", "Earlier today")
        OTRO_DIA -> L.t("Otro día", "Another day")
    }
}

/** Números de emergencia de Perú que la hoja ofrece llamar. */
enum class LineaAyuda(val numero: String?) {
    /** Policía Nacional del Perú. */
    POLICIA("105"),
    /** SAMU, ambulancias del Ministerio de Salud. */
    SAMU("106"),
    /** Línea 100 del MIMP: violencia familiar y sexual. */
    LINEA_100("100"),
    /** Contacto de emergencia guardado: el número lo resuelve la hoja. */
    CONTACTO(null);

    val tituloLlamar: String get() = when (this) {
        POLICIA -> L.t("Llamar al 105", "Call 105")
        SAMU -> L.t("Llamar al 106", "Call 106")
        LINEA_100 -> L.t("Llamar a la Línea 100", "Call Línea 100")
        CONTACTO -> L.t("Llamar a mi contacto", "Call my contact")
    }

    /** Explica qué pasará al confirmar. El contacto muestra su nombre y número. */
    val mensajeConfirmacion: String? get() = when (this) {
        POLICIA -> L.t("Se abrirá la aplicación de teléfono para llamar a la central de emergencias.",
            "The Phone app will open to call emergency services.")
        SAMU -> L.t("Se abrirá la aplicación de teléfono para pedir una ambulancia al SAMU.",
            "The Phone app will open to request an ambulance from SAMU.")
        LINEA_100 -> L.t("Se abrirá la aplicación de teléfono para llamar a la Línea 100.",
            "The Phone app will open to call Línea 100.")
        CONTACTO -> null
    }
}

/** Algo concreto que conviene hacer después de reportar. */
data class PasoSeguridad(
    val id: String,
    val icono: ImageVector,
    val titulo: String,
    val detalle: String,
    val llamada: LineaAyuda? = null
)

/** Datos del reporte mientras se completa la hoja. */
data class ReporteSeguridad(
    /** Único dato obligatorio: con él ya se puede enviar. */
    val incidente: IncidenteSeguridad? = null,
    val objetos: Set<ObjetoRobado> = emptySet(),
    val lugar: LugarIncidente? = null,
    /** Línea o placa, solo cuando pasó dentro del micro. */
    val detalleMicro: String = "",
    val momento: MomentoIncidente = MomentoIncidente.AHORA,
    val coordenada: LatLng? = null,
    val anonimo: Boolean = true
) {
    /** Objetos que cuentan para el reporte: solo se preguntan en un robo. */
    val objetosReportados: List<ObjetoRobado>
        get() = if (incidente != IncidenteSeguridad.ROBO) emptyList() else ObjetoRobado.entries.filter { it in objetos }

    /** Lugar con la línea o placa, si se indicó. */
    val lugarDescrito: String?
        get() {
            val lugar = lugar ?: return null
            val detalle = detalleMicro.trim()
            return if (lugar != LugarIncidente.MICRO || detalle.isEmpty()) lugar.titulo else lugar.titulo + " · " + detalle
        }

    /** Pasos en orden de urgencia según lo reportado. [nombreContacto] es null
     *  sin un contacto de emergencia válido; vacío si hay número pero no nombre. */
    fun pasos(nombreContacto: String?): List<PasoSeguridad> {
        val incidente = incidente ?: return emptyList()
        val pasos = mutableListOf<PasoSeguridad>()
        val objetos = objetosReportados.toSet()
        val personal = setOf(IncidenteSeguridad.ROBO, IncidenteSeguridad.ACOSO, IncidenteSeguridad.AGRESION)

        if (momento == MomentoIncidente.AHORA) pasos += PasoSeguridad("salvo", Icons.Filled.Shield,
            L.t("Ponte a salvo", "Get to safety"),
            L.t("Busca un lugar con gente y luz. Si sigues en peligro, llama a la Policía al 105.",
                "Find a busy, well-lit place. If you're still in danger, call the police at 105."), LineaAyuda.POLICIA)
        if (incidente == IncidenteSeguridad.AGRESION) pasos += PasoSeguridad("herido", Icons.Filled.MedicalServices,
            L.t("Si alguien está herido", "If someone is hurt"),
            L.t("Llama al SAMU al 106 para pedir una ambulancia.", "Call SAMU at 106 for an ambulance."), LineaAyuda.SAMU)
        if (incidente == IncidenteSeguridad.ACOSO) pasos += PasoSeguridad("linea100", Icons.Filled.Phone,
            L.t("Pide orientación", "Get support"),
            L.t("La Línea 100 atiende gratis casos de violencia y acoso sexual, las 24 horas.",
                "Línea 100 offers free 24-hour support for violence and sexual harassment."), LineaAyuda.LINEA_100)
        // En Android el equipo se localiza o bloquea en Encontrar mi dispositivo de Google.
        if (ObjetoRobado.CELULAR in objetos) pasos += PasoSeguridad("celular", Icons.Filled.PhonelinkLock,
            L.t("Bloquea tu celular", "Block your phone"),
            L.t("Pide a tu operador bloquear la línea y el equipo (IMEI). Si es un Android, márcalo como perdido en google.com/android/find.",
                "Ask your carrier to block the line and the device (IMEI). If it's an Android, mark it as lost at google.com/android/find."))
        if (ObjetoRobado.BILLETERA in objetos || ObjetoRobado.TARJETAS in objetos) pasos += PasoSeguridad("tarjetas", Icons.Filled.CreditCardOff,
            L.t("Bloquea tus tarjetas", "Block your cards"),
            L.t("Hazlo desde la app o la central telefónica de tu banco.", "Do it from your bank's app or phone line."))
        if (nombreContacto != null && incidente in personal) {
            val nombre = nombreContacto.trim()
            pasos += PasoSeguridad("contacto", Icons.Filled.Person,
                if (nombre.isEmpty()) L.t("Avisa a tu contacto", "Tell your contact") else L.f("Avisa a {0}", "Tell {0}", nombre),
                L.t("Cuéntale dónde estás y cómo te encuentras.", "Tell them where you are and how you're doing."), LineaAyuda.CONTACTO)
        }
        if (incidente in personal) pasos += PasoSeguridad("denuncia", Icons.Filled.AccountBalance,
            L.t("Haz la denuncia", "File a police report"),
            if (incidente == IncidenteSeguridad.ROBO)
                L.t("Acércate a la comisaría más cercana. La denuncia te servirá para seguros y trámites.",
                    "Go to the nearest police station. You'll need the report for insurance and paperwork.")
            else L.t("Acércate a la comisaría más cercana; puedes ir con alguien de confianza.",
                "Go to the nearest police station; you can bring someone you trust."))
        if (ObjetoRobado.DOCUMENTOS in objetos) pasos += PasoSeguridad("documentos", Icons.Filled.Badge,
            L.t("Recupera tus documentos", "Replace your documents"),
            L.t("Pide un duplicado del DNI en RENIEC. Si era tu carné de la UTP, avisa en tu campus.",
                "Request a duplicate ID from RENIEC. If it was your UTP card, let your campus know."))
        if (incidente == IncidenteSeguridad.SOSPECHOSO) pasos += PasoSeguridad("compania", Icons.Filled.People,
            L.t("Busca compañía", "Stay with others"),
            L.t("Espera el micro cerca de otras personas y guarda el celular mientras esperas.",
                "Wait for the bus near other people and keep your phone out of sight."))
        if (incidente == IncidenteSeguridad.ZONA_INSEGURA) pasos += PasoSeguridad("luz", Icons.Filled.Lightbulb,
            L.t("Prefiere un paradero con luz", "Choose a well-lit stop"),
            L.t("De noche, espera en paraderos iluminados y con gente.", "At night, wait at well-lit, busy stops."))
        return pasos
    }

    /** Texto para compartir el reporte (con un familiar o para la denuncia). */
    fun textoCompartir(descripcion: String, direccion: String?, fecha: Date): String? {
        val incidente = incidente ?: return null
        val lineas = mutableListOf(L.t("Reporte de seguridad", "Safety report"),
            L.f("Qué pasó: {0}", "What happened: {0}", incidente.titulo))
        objetosReportados.takeIf { it.isNotEmpty() }?.let {
            lineas += L.f("Se llevaron: {0}", "Taken: {0}", it.joinToString(", ") { o -> o.titulo })
        }
        lugarDescrito?.let { lineas += L.f("Lugar: {0}", "Place: {0}", it) }
        lineas += L.f("Cuándo: {0}", "When: {0}", momento.titulo)
        coordenada?.let { c ->
            val texto = direccion ?: String.format(Locale.US, "%.5f, %.5f", c.latitude, c.longitude)
            lineas += L.f("Ubicación: {0}", "Location: {0}", texto)
            lineas += String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", c.latitude, c.longitude)
        }
        descripcion.trim().takeIf { it.isNotEmpty() }?.let { lineas += it }
        lineas += L.f("Reportado: {0}", "Reported: {0}",
            SimpleDateFormat("d MMM HH:mm", Locale.forLanguageTag(L.codigo)).format(fecha))
        return lineas.joinToString("\n")
    }

    companion object {
        const val MAX_DETALLE_MICRO = 40

        fun coordenadasTexto(c: LatLng): String = String.format(Locale.US, "%.4f, %.4f", c.latitude, c.longitude)
    }
}
