package com.example.rutautpnative.ui.screens.mapa

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rutautpnative.navigation.ControlSeleccion
import com.example.rutautpnative.data.geo.PolylineMatching
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.data.gtfs.TransporteApp
import com.example.rutautpnative.data.places.PlacesService
import com.example.rutautpnative.data.places.DestinoReciente
import com.example.rutautpnative.data.LugaresStore
import com.example.rutautpnative.model.LugarGuardado
import com.example.rutautpnative.model.CategoriaLugar
import com.example.rutautpnative.data.places.BusquedaLocalDestinos
import com.example.rutautpnative.data.ConectividadService
import com.example.rutautpnative.data.routing.TransitPlanner
import com.example.rutautpnative.data.routing.CaminataDirecta
import com.example.rutautpnative.data.routing.RecorridoVigente
import com.example.rutautpnative.data.tracking.RouteChangesService
import com.example.rutautpnative.data.tracking.MQTTTrackingProvider
import com.example.rutautpnative.data.tracking.OccupancyService
import com.example.rutautpnative.data.tracking.ProblemaFlota
import com.example.rutautpnative.data.tracking.VehicleDataOrigin
import com.example.rutautpnative.data.tracking.VehicleETACache
import com.example.rutautpnative.data.tracking.VehiclePosition
import com.example.rutautpnative.data.ubicacion.LocationService
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.AppPrimary
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.CameraPositionState
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

// Modelos

//----Fuente de la flota (VehicleTrackingSource del iOS)----
enum class FuenteFlota { SIMULADA, REAL }

//----Bus animado sobre ruta real (puerto de `BusAnimado`, iOS rama 3D-BUS)----
// La posicion es SIMULADA (el feed estatico no trae GPS) pero la geometria es
// REAL: cada bus avanza por el shape GTFS de su linea, por DISTANCIA recorrida
// (no por fraccion de segmento) y rebota en los extremos del recorrido.
data class BusAnimado(
    val id: String,                       // "simulated-<route_id>"
    val linea: String,                    // "10", "C-01"
    val rutaId: String,                   // route_id GTFS: enlaza con el detalle de Rutas
    val empresa: String,
    val tipo: String,                     // "Bus"
    val variante: String,                 // variante original del feed, sin traducir
    val minutosLlegada: Int?,            // ETA derivado del headway
    val color: Color,                     // color de la linea GTFS
    val lat: Double,
    val lon: Double,
    val heading: Double,                  // rumbo de brujula [0,360); -1 desconocido
    val rutaCoordenadas: List<LatLng>,    // waypoints decimados
    val acumulados: DoubleArray,          // distancia acumulada por waypoint (m)
    val rumbosSegmento: DoubleArray,       // rumbo forward [0,360) de cada segmento
    val longitudTotalM: Double,
    val distanciaM: Double,               // avance sobre el shape (0...longitudTotalM)
    val velocidadMS: Double,              // crucero propia del vehiculo
    val isMovingForward: Boolean,
    val tramoActual: Int,                 // cache del segmento [i, i+1]
    val fuente: FuenteFlota = FuenteFlota.SIMULADA,
    val dataOrigin: VehicleDataOrigin = VehicleDataOrigin.SIMULATED,
    val simulationRunId: String? = null,
    val controlRevision: Long? = null,
    val scenarioOccupancy: String? = null
) {
    val ocupacionRecibida: OccupancyService.EstadoOcupacion?
        get() = if (fuente == FuenteFlota.REAL && dataOrigin == VehicleDataOrigin.SIMULATED && scenarioOccupancy != null)
            OccupancyService.EstadoOcupacion.entries.firstOrNull { it.valorPayload == scenarioOccupancy }
        else null

    val idParaReportarOcupacion: String?
        get() = id.removePrefix("real-").takeIf {
            fuente == FuenteFlota.REAL && dataOrigin == VehicleDataOrigin.OBSERVED && !it.startsWith("sim:", true)
        }

    // La variante del feed no se confunde con una matricula ni se traduce.
    val ramalTexto: String
        get() = if (variante.isEmpty()) L.t("S/D", "N/A") else L.f("Ramal {0}", "Branch {0}", (variante).toString())

    // Simulado: "N MIN". Real: "~N MIN" (aproximado) o "SIN ETA" si el
    // estimador no puede (no se inventa).
    val etiquetaLlegada: String
        get() = when {
            minutosLlegada == null -> L.t("SIN ETA", "NO ETA")
            fuente == FuenteFlota.REAL -> "~$minutosLlegada MIN"
            else -> "$minutosLlegada MIN"
        }
}

data class DestinoChip(
    val id: Int,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val lat: Double,
    val lon: Double
)

//----Sugerencia de autocompletado del buscador (Fase 4)----
data class SugerenciaLugar(
    val titulo: String,
    val subtitulo: String,
    val lat: Double,
    val lon: Double
)

// Modelo de vista
// NOTA (convención del proyecto): este ViewModel usa mutableStateOf de Compose
// (fue de los primeros escritos). Los ViewModels nuevos usan StateFlow puro
// (ver GuardadoViewModel/SeguridadViewModel). Migrar solo si hay refactor mayor.
class MapaViewModel(
    private val servicios: ServiciosMapa = ServiciosMapa(),
    camara: ControlCamaraMapa? = null
) : ViewModel() {

    var cameraPositionState = CameraPositionState(
        position = CameraPosition.fromLatLngZoom(TransporteApp.referenciaInicio, 14f)
    )
    private val controlCamara = camara ?: CamaraGoogle(cameraPositionState)
    private val seleccion = ControlSeleccion<DestinoChip>()
    private val revisionSugerencias = ControlSeleccion<Unit>()
    private var busquedaJob: Job? = null
    private var cercanasJob: Job? = null
    private val cargaPanel = ControlSeleccion<Unit>()
    var cargandoCatalogo by mutableStateOf(false); private set
    var errorCatalogo by mutableStateOf(false); private set
    private var camaraJob: Job? = null
    private var objetivoCamara: Pair<LatLng, Float>? = null

    //----Flota animada sobre shapes GTFS (Fase 2)----
    // flotaBuses: estado vivo NO publicado (muta a 20 Hz).
    // busesAnimados: instantanea publicada solo cuando algun bus se movio
    // >= 1.5 m o cambio de sentido (~7 publicaciones/seg a velocidad urbana),
    // para no redibujar el mapa 20 veces por segundo (igual que iOS).
    var busesAnimados by mutableStateOf<List<BusAnimado>>(emptyList())
        private set

    //----Flota REAL MQTT (Fase 6)----
    // Con broker configurado, la flota real toma el control y la simulacion
    // propia NO arranca (mutuamente excluyentes, como el iOS). El badge
    // "EN VIVO" del panel inferior refleja esta fuente.
    var fuenteFlota by mutableStateOf(FuenteFlota.SIMULADA)
        private set
    var problemaFlota by mutableStateOf<ProblemaFlota?>(null)
        private set

    //----Frescura de las posiciones reales (hayPosicionesRealesRecientes iOS)----
    // Tener credenciales no demuestra que HAYAN llegado posiciones: el
    // proveedor retira los vehiculos cuando sus datos caducan, asi que el
    // header anuncia "DATOS RECIENTES" solo con flota viva.
    var hayPosicionesRealesRecientes by mutableStateOf(false)
        private set

    private var providerReal: MQTTTrackingProvider? = null
    private var flotaRealJob: Job? = null
    private var catalogoPorId: Map<String, RutaGTFS> = emptyMap()
    // Una sola cola para las proyecciones GPS. Cada catálogo tiene su propia
    // caché para poder reemplazarlo sin mutar la que aún está en uso.
    private val colaLlegadas = Channel<List<VehiclePosition>>(Channel.CONFLATED)
    private var etaCache = VehicleETACache()
    private var avisos: List<RouteChangesService.AlertaCambio> = emptyList()
    private var firmaAvisos = emptyList<String>()
    private var radioBusqueda = TransitPlanner.RADIO_PIE_METROS
    var avisosDestacados by mutableStateOf<Set<String>>(emptySet()); private set
    private var destacarJob: Job? = null

    fun destacarAvisos(ids: Set<String>) {
        avisosDestacados = ids
        destacarJob?.cancel()
        destacarJob = viewModelScope.launch {
            delay(120_000)
            avisosDestacados = emptySet()
        }
    }

    fun actualizarAvisos(nuevos: List<RouteChangesService.AlertaCambio>) {
        avisos = nuevos
        val firma = nuevos.filter { it.motivo?.cambiaRecorrido == true && it.coordenadaFin != null }
            .map { "${it.id}|${it.routeId}|${it.lat}|${it.lon}|${it.endLat}|${it.endLon}|${it.path}" }.sorted()
        if (firma == firmaAvisos) return
        firmaAvisos = firma
        viewModelScope.launch {
            val base = servicios.rutas()
            val vigentes = RecorridoVigente.catalogo(avisos, base)
            catalogoPorId = vigentes.associateBy { it.id }
            etaCache = VehicleETACache().apply { instalar(catalogoPorId) }
            refrescarLlegadas()
        }
        recargarCercanas(destinoSeleccionado?.let { LatLng(it.lat, it.lon) } ?: coordenadaInicio)
        destinoSeleccionado?.let { calcularRutaHacia(LatLng(it.lat, it.lon)) }
    }

    // Popup del bus tocado (marker 3D o BusCard del panel).
    var busSeleccionado by mutableStateOf<BusAnimado?>(null)
        private set

    fun seleccionarBus(bus: BusAnimado?) { busSeleccionado = bus }

    fun centrarBus(bus: BusAnimado) {
        cancelarCentrado()
        val actual = busesAnimados.firstOrNull { it.id == bus.id } ?: bus
        seleccionarBus(null)
        enfocarPunto(LatLng(actual.lat, actual.lon), 17f)
    }

    private var flotaBuses: List<BusAnimado> = emptyList()
    private var ultimasPublicadas: List<BusAnimado> = emptyList()

    var textoBusqueda by mutableStateOf("")

    //----Sugerencias del buscador (Fase 4)----
    var sugerencias by mutableStateOf<List<SugerenciaLugar>>(emptyList())
        private set

    var mensajeBusqueda: String? by mutableStateOf(null)
        private set

    var buscandoSugerencias by mutableStateOf(false)
        private set

    private var sugerenciasJob: Job? = null

    /// Consulta sugerencias con debounce. SOLO con el campo enfocado (igual
    /// que iOS): el texto que pone un chip, una sugerencia o un lugar externo
    /// no dispara consultas.
    fun actualizarTextoBusqueda(texto: String, campoEnfocado: Boolean) {
        textoBusqueda = texto
        mensajeBusqueda = null
        sugerenciasJob?.cancel()
        val tokenSugerencias = revisionSugerencias.invalidar()
        val revisionSeleccion = seleccion.revision
        val t = texto.trim()
        if (!campoEnfocado || t.length < 3) {
            sugerencias = emptyList()
            buscandoSugerencias = false
            return
        }
        buscandoSugerencias = true
        sugerenciasJob = viewModelScope.launch {
            val local = ConectividadService.soloDatosLocales
            if (!local) delay(200)
            val r = if (local) PlacesService.ResultadoSugerencias.Exito(
                BusquedaLocalDestinos.buscar(t, userRealCoordinate ?: coordenadaInicio)
            ) else servicios.sugerir(t)
            if (!revisionSugerencias.vigente(tokenSugerencias) || !seleccion.vigente(revisionSeleccion)) return@launch
            when (r) {
                is PlacesService.ResultadoSugerencias.Exito ->
                    sugerencias = r.sugerencias.map {
                        SugerenciaLugar(it.nombre, it.direccion, it.lat, it.lon)
                    }
                else -> {
                    sugerencias = emptyList()
                    mensajeBusqueda = when (r) {
                        PlacesService.ResultadoSugerencias.SinConfiguracion -> L.t("Configura la búsqueda en Perfil → Conexión de transporte.", "Set up search in Profile → Transport connection.")
                        PlacesService.ResultadoSugerencias.NoAutorizado -> L.t("No se pudo autorizar el servicio de búsqueda.", "The search service could not be authorized.")
                        PlacesService.ResultadoSugerencias.Error -> L.t("No se pudo buscar. Revisa tu conexión e inténtalo de nuevo.", "Search failed. Check your connection and try again.")
                        else -> null
                    }
                }
            }
            buscandoSugerencias = false
        }
    }

    fun limpiarSugerencias() {
        revisionSugerencias.invalidar()
        sugerenciasJob?.cancel()
        sugerencias = emptyList()
        buscandoSugerencias = false
    }

    /// Tap en una sugerencia: entra por el mismo flujo que un lugar externo
    /// (camara + flota + itinerario). Equivale a seleccionarSugerencia iOS.
    fun seleccionarSugerencia(s: SugerenciaLugar) {
        limpiarSugerencias()
        seleccionarLugarExterno(titulo = s.titulo, lat = s.lat, lon = s.lon)
    }

    val destinoSeleccionado: DestinoChip? get() = seleccion.seleccion

    private fun invalidarTrabajos(): Long {
        cancelarCentrado()
        cargaPanel.invalidar()
        cargandoCatalogo = false
        val token = seleccion.invalidar()
        busquedaJob?.cancel()
        cercanasJob?.cancel()
        camaraJob?.cancel()
        itinerarioJob?.cancel()
        alternativaJob?.cancel()
        limpiarSugerencias()
        calculandoItinerario = false
        seleccionandoAlternativa = false
        itinerario = null
        caminataDirecta = null
        alternativas = emptyList()
        destacadas = emptyList()
        alternativasAceptadas = emptySet()
        mensajeAlternativa = null
        rutasCercanas = emptyList()
        busSeleccionado = null
        if (providerReal == null) {
            detenerAnimacion(); flotaBuses = emptyList(); busesAnimados = emptyList()
        }
        return token
    }

    private var animacionJob: Job? = null
    private var visible = false

    // Destinos conocidos
    // Los iconos se asignan en MapaScreen para evitar dependencia de Compose aquí
    var destinos by mutableStateOf<List<DestinoChip>>(emptyList())

    // Rutas reales del feed cuyo recorrido pasa cerca del punto de anclaje actual
    // (destino seleccionado o campus UTP por defecto).
    var rutasCercanas by mutableStateOf<List<RutaGTFS>>(emptyList())
        private set

    // Como en iOS, el límite de marcadores del mapa no recorta las tarjetas de líneas cercanas.
    private val idsCercanos by derivedStateOf { rutasCercanas.mapTo(hashSetOf()) { it.id } }
    val busesDelPanel by derivedStateOf {
        val ids = idsCercanos
        busesAnimados.filter { it.rutaId in ids }
    }

    //----Sede de trabajo / Buses UTP (puerto del bloque homónimo del iOS)----
    // Referencia del mapa: campus UTP (con o sin buses UTP) o sede elegida.
    var utpComoReferencia by mutableStateOf(TransporteApp.utpComoReferencia)
        private set
    var sedeTrabajo by mutableStateOf(TransporteApp.sedeVisible)
        private set

    /// Punto de referencia del mapa (coordenadaInicio del iOS).
    val coordenadaInicio: LatLng
        get() = if (utpComoReferencia) GTFSRepository.coordenadaUTP
        else sedeTrabajo?.let { LatLng(it.lat, it.lon) } ?: userRealCoordinate ?: LatLng(-8.1090, -79.0270)

    /// Refresca el marcador, la cámara y las líneas cercanas tras un cambio
    /// de sede o de modo de transporte (actualizarSedeTrabajo del iOS).
    fun actualizarSedeTrabajo() {
        val nueva = TransporteApp.sedeVisible
        val campus = TransporteApp.utpComoReferencia
        if (sedeTrabajo?.id == nueva?.id && utpComoReferencia == campus) return
        invalidarTrabajos()
        sedeTrabajo = nueva
        utpComoReferencia = campus
        refrescarLlegadas()
        if (destinoSeleccionado == null) enfocarPunto(coordenadaInicio, 14f)
        recargarCercanas(destinoSeleccionado?.let { LatLng(it.lat, it.lon) } ?: coordenadaInicio)
        destinoSeleccionado?.let { calcularRutaHacia(LatLng(it.lat, it.lon)) }
    }

    //----Itinerario a pie + bus (Fase 3)----
    // Puerto del bloque `itinerario` del MapaViewModel.swift de iOS: plan
    // puerta-a-puerta caminata -> bus GTFS -> caminata.
    var itinerario by mutableStateOf<TransitPlanner.Plan?>(null)
        private set

    var calculandoItinerario by mutableStateOf(false)
        private set

    /// Destino tan cerca que conviene ir caminando: reemplaza a la guía en micro.
    var caminataDirecta by mutableStateOf<CaminataDirecta?>(null)
        private set

    /// Hay una guía a la vista: en micro o a pie.
    val mostrandoGuia: Boolean get() = itinerario != null || caminataDirecta != null

    // "Necesitamos tu ubicacion..." / "No encontramos una linea directa...".
    var mensajeRuta by mutableStateOf<String?>(null)
        private set

    var alternativas by mutableStateOf<List<TransitPlanner.Plan>>(emptyList())
        private set
    var destacadas by mutableStateOf<List<TransitPlanner.Destacada>>(emptyList())
        private set
    var seleccionandoAlternativa by mutableStateOf(false)
        private set
    var mensajeAlternativa by mutableStateOf<String?>(null)
        private set
    /// Opciones con su caminata real ya comprobada: instaladas o tarjetas que
    /// cumplieron el límite (alternativasAceptadas de iOS). Elegir una la
    /// instala sin repetir Directions ni rechazarla, aunque sea la sugerencia
    /// que excede el límite porque ninguna otra lo cumplía.
    private var alternativasAceptadas: Set<String> = emptySet()
    private var alternativaJob: Job? = null
    /// Opciones que se comprueban con la caminata real antes de quedarse con
    /// la de menos caminata como sugerencia. Las tarjetas que no entren entre
    /// ellas se comprueban después: antes de recurrir a esa sugerencia o, con
    /// la guía ya instalada, en segundo plano.
    private val OPCIONES_COMPROBADAS = 6
    private var itinerarioJob: Job? = null

    fun seleccionarAlternativa(plan: TransitPlanner.Plan) {
        if (plan.optionID == itinerario?.optionID) return
        val candidato = alternativas.firstOrNull { it.optionID == plan.optionID } ?: return
        camaraManual = false
        cancelarCentrado()
        alternativaJob?.cancel()
        // Elegir una tarjeta corta la búsqueda y la comprobación en segundo plano.
        if (itinerarioJob?.isActive == true) {
            itinerarioJob?.cancel()
            calculandoItinerario = false
        }
        // Ya se guió con su caminata real: basta reinstalarla. Antes se volvía a
        // comprobar y la sugerencia instalada por falta de otra se rechazaba al
        // regresar a su tarjeta: el carrusel mostraba una opción y el mapa otra.
        if (candidato.optionID in alternativasAceptadas) {
            seleccionandoAlternativa = false
            instalarItinerario(candidato)
            return
        }
        val destino = destinoSeleccionado?.id
        val token = seleccion.revision
        alternativaJob = viewModelScope.launch {
            // «Comprobando caminatas…» solo cuando de verdad se consulta Directions.
            seleccionandoAlternativa = true
            mensajeAlternativa = null
            try {
                val verificada = TransitPlanner.conCaminatasReales(candidato, servicios.caminar)
                coroutineContext.ensureActive()
                if (!seleccion.vigente(token) || destinoSeleccionado?.id != destino) return@launch
                if (!cumpleCaminata(verificada, radioBusqueda)) {
                    // Como en la búsqueda, deja de ofrecerse, también como tarjeta:
                    // el carrusel vuelve a la opción instalada sin poder elegirla otra vez.
                    quitarOpcion(candidato.optionID)
                    val lineas = listOfNotNull(candidato.ruta, candidato.transbordo?.ruta).joinToString(" → ") { it.lineaConLetra }
                    mensajeAlternativa = L.f("La caminata de la opción {0} supera el límite permitido. Elige otra ruta.",
                        "The walking distance for option {0} exceeds the allowed limit. Choose another route.", lineas)
                } else {
                    instalarItinerario(verificada)
                }
            } finally { if (isActive && seleccion.vigente(token)) seleccionandoAlternativa = false }
        }
    }

    /// La caminata real cabe en el límite de la búsqueda en cada extremo y el
    /// transbordo no obliga a caminar de más (cumpleCaminata de iOS).
    private fun cumpleCaminata(plan: TransitPlanner.Plan, limite: Double): Boolean =
        plan.caminataBoardMetros <= limite && plan.caminataDestinoMetros <= limite && plan.dentroDeLimiteTransbordo

    /// Deja de ofrecer una opción: sale de la lista y de las tarjetas.
    private fun quitarOpcion(optionID: String) {
        alternativas = alternativas.filterNot { it.optionID == optionID }
        destacadas = destacadas.filterNot { it.plan.optionID == optionID }
    }

    /// Cambia una opción por su versión con caminatas reales en la lista y las tarjetas.
    private fun reemplazarOpcion(plan: TransitPlanner.Plan) {
        alternativas = alternativas.map { if (it.optionID == plan.optionID) plan else it }
        destacadas = destacadas.map { if (it.plan.optionID == plan.optionID) it.copy(plan = plan) else it }
    }

    /// Instala la guía elegida y la deja como aceptada.
    private fun instalarItinerario(plan: TransitPlanner.Plan) {
        itinerario = plan
        alternativasAceptadas = alternativasAceptadas + plan.optionID
        if (alternativas.none { it.optionID == plan.optionID }) alternativas = alternativas + plan
        reemplazarOpcion(plan)
        mensajeRuta = null
        mensajeAlternativa = null
        solicitarEncuadre()
    }

    /// Instala la opción comprobada como recomendada si todavía no hay otra.
    /// `masCercana`: sube prácticamente igual de cerca que las opciones
    /// sensatas que quedan; lleva esa etiqueta si ninguna otra tarjeta la tiene.
    private fun instalarRecomendada(plan: TransitPlanner.Plan, masCercana: Boolean) {
        if (destacadas.none { TransitPlanner.Categoria.RECOMENDADA in it.categorias }) {
            val previas = destacadas.firstOrNull { it.plan.optionID == plan.optionID }?.categorias.orEmpty()
            val resto = destacadas.filterNot { it.plan.optionID == plan.optionID }
            val cercana = masCercana && resto.none { TransitPlanner.Categoria.SUBIDA_CERCANA in it.categorias }
            val categorias = TransitPlanner.Categoria.entries.filter {
                it == TransitPlanner.Categoria.RECOMENDADA || (it == TransitPlanner.Categoria.SUBIDA_CERCANA && cercana) || it in previas
            }.toSet()
            destacadas = (listOf(TransitPlanner.Destacada(plan, categorias)) + resto).take(3)
        }
        instalarItinerario(plan)
    }

    /// «Más cercana» cayó con las que no cumplen: la hereda la instalada si
    /// sube prácticamente igual de cerca que las opciones sensatas que quedan.
    private fun subeMasCerca(subida: Double, sensatas: Set<String>): Boolean {
        val menor = alternativas.filter { it.optionID in sensatas }.minOfOrNull { it.caminataBoardMetros } ?: subida
        return subida <= menor + TransitPlanner.EMPATE_SUBIDA
    }

    /// Comprueba con la caminata real las demás tarjetas, detrás de la guía ya
    /// instalada. La que no cumple deja de ofrecerse antes de que se elija; la
    /// que cumple guarda su caminata y elegirla la instala sin esperar a
    /// Directions. Elegir otra tarjeta o buscar otro destino la corta.
    private suspend fun comprobarTarjetas(token: Long, limite: Double) {
        for (candidato in destacadas.map { it.plan }) {
            if (candidato.optionID in alternativasAceptadas) continue
            val plan = TransitPlanner.conCaminatasReales(candidato, servicios.caminar)
            currentCoroutineContext().ensureActive()
            if (!seleccion.vigente(token)) return
            if (!cumpleCaminata(plan, limite)) { quitarOpcion(plan.optionID); continue }
            reemplazarOpcion(plan)
            alternativasAceptadas = alternativasAceptadas + plan.optionID
        }
    }

    //----GPS real (Fase 1)----
    // Posicion del usuario en vivo: nula hasta el primer fix. Dibuja el
    // marcador del mapa y sera el origen de rutas/itinerarios (fases 3+).
    var userRealCoordinate: LatLng? by mutableStateOf(null)
        private set

    private var gpsJob: Job? = null
    private var ultimoFixMs = 0L
    private var lecturaJob: Job? = null
    private var priorizarUsuario = false
    var buscandoUbicacion by mutableStateOf(false)
        private set
    var falloAlCentrar by mutableStateOf(false)
        private set

    fun iniciarGPS() {
        if (gpsJob?.isActive == true || !LocationService.estaAutorizado) return
        gpsJob = viewModelScope.launch {
            // Aprovechar una lectura reciente del sistema mientras llega el
            // primer evento del GPS, sin lanzar una segunda petición activa.
            launch cache@{
                val loc = LocationService.lecturaParaMapa(VIGENCIA_GPS_MS, soloCache = true) ?: return@cache
                if (userRealCoordinate == null && LocationService.estaAutorizado) {
                    val lectura = PosicionMapa(LatLng(loc.latitude, loc.longitude), loc.elapsedRealtimeNanos / 1_000_000L)
                    if (recibirPosicion(lectura)) lecturaJob?.cancel()
                }
            }
            LocationService.currentLocation().collect { loc ->
                val lectura = PosicionMapa(LatLng(loc.latitude, loc.longitude), loc.elapsedRealtimeNanos / 1_000_000L)
                if (recibirPosicion(lectura)) lecturaJob?.cancel()
            }
        }
    }

    private fun recibirPosicion(lectura: PosicionMapa): Boolean {
        if (lectura.instanteMs < ultimoFixMs || servicios.reloj() - lectura.instanteMs !in 0..VIGENCIA_GPS_MS) return false
        val primerPunto = userRealCoordinate == null
        ultimoFixMs = lectura.instanteMs
        userRealCoordinate = lectura.punto
        if (buscandoUbicacion) {
            buscandoUbicacion = false
            if (priorizarUsuario) enfocarPunto(lectura.punto, ZOOM_PERSONA)
        }
        if (primerPunto) destinoSeleccionado?.let { calcularRutaHacia(LatLng(it.lat, it.lon)) }
        return true
    }

    fun detenerGPS() {
        gpsJob?.cancel()
        gpsJob = null
        userRealCoordinate = null
        ultimoFixMs = 0L
        cancelarCentrado()
    }

    private fun cancelarCentrado() {
        lecturaJob?.cancel()
        lecturaJob = null
        buscandoUbicacion = false
        priorizarUsuario = false
        falloAlCentrar = false
    }

    // El flujo continuo exige 5 m de desplazamiento. Si la persona está quieta,
    // pedir una lectura independiente y aceptar la primera respuesta reciente.
    private fun solicitarPosicion() {
        if (buscandoUbicacion) return
        buscandoUbicacion = true
        lecturaJob = viewModelScope.launch {
            val lectura = withTimeoutOrNull(8_000L) { servicios.localizar(VIGENCIA_GPS_MS) }
            if (!isActive || !buscandoUbicacion) return@launch
            if (lectura != null && recibirPosicion(lectura)) return@launch
            buscandoUbicacion = false
            falloAlCentrar = priorizarUsuario
            priorizarUsuario = false
            if (userRealCoordinate == null && destinoSeleccionado != null) {
                calculandoItinerario = false
                if (!falloAlCentrar && !camaraManual) destinoSeleccionado?.let {
                    enfocarPunto(LatLng(it.lat, it.lon), 15f)
                }
                mensajeRuta = L.t("No pudimos obtener tu ubicación. Vuelve a tocar la flecha.",
                    "We couldn't get your location. Tap the arrow again.")
            }
        }
    }

    fun recenterOnUser() {
        priorizarUsuario = true
        falloAlCentrar = false
        iniciarGPS()
        val pos = userRealCoordinate
        if (pos != null && servicios.reloj() - ultimoFixMs in 0..VIGENCIA_GPS_MS) {
            enfocarPunto(pos, ZOOM_PERSONA)
        } else {
            solicitarPosicion()
        }
    }

    // Al abrir el mapa (sin destino), muestra las líneas cercanas a la
    // referencia vigente: campus UTP o sede de trabajo.
    init {
        viewModelScope.launch {
            // La decision de fuente va ANTES de recargar lineas (mismo orden
            // que el iOS): si la real toma el control, el resultado simulado
            // no debe pisarla.
            if (!servicios.utpPendiente()) iniciarFlotaRealSiConfigurada()
            recargarCercanas(coordenadaInicio)
            if (!servicios.utpPendiente()) {
                val catalogo = servicios.rutas()
                // No competir con las primeras teselas y los marcadores.
                // Una búsqueda explícita puede preparar sus datos de inmediato.
                delay(900L)
                BusquedaLocalDestinos.preparar(catalogo)
                TransitPlanner.prepararGeometrias(catalogo)
            }
        }
    }

    //----Flota real (puerto de iniciarFlotaReal/aplicarFlotaReal del iOS)----

    /// Con canal MQTT configurado: carga el catalogo completo (route_id es
    /// unico; `linea` no) para resolver empresa/color/varieta, arranca el
    /// consumidor y cada mensaje reconstruye la flota viva. Los buses REALES
    /// traen geometria VACIA a proposito: la posicion la fija cada mensaje
    /// del broker, la animacion local no los toca.
    private fun iniciarFlotaRealSiConfigurada() {
        val provider = servicios.proveedor() ?: return
        providerReal = provider
        viewModelScope.launch {
            // El catalogo se carga antes de arrancar el consumo para poder
            // resolver desde el primer mensaje.
            val catalogo = servicios.rutas()
            kotlin.coroutines.coroutineContext.ensureActive()
            catalogoPorId = RecorridoVigente.catalogo(avisos, catalogo).associateBy { it.id }
            etaCache = VehicleETACache().apply { instalar(catalogoPorId) }
            fuenteFlota = FuenteFlota.REAL
            detenerAnimacion()
            provider.start()
            if (!visible) provider.pausar()
            flotaRealJob = viewModelScope.launch {
                launch { provider.problema.collect { problemaFlota = it } }
                launch {
                    // Procesar un lote a la vez. Si el simulador publica más
                    // rápido, conservar solo el último lote pendiente.
                    for (lote in colaLlegadas) if (visible) aplicarFlotaReal(lote)
                }
                provider.posiciones.collect { nuevas ->
                    if (visible) colaLlegadas.trySend(nuevas)
                }
            }
        }
    }

    private suspend fun aplicarFlotaReal(posiciones: List<VehiclePosition>) {
        // El ETA se refiere al destino o al inicio vigente (campus/sede/ubicación).
        val ancla = destinoSeleccionado?.let { LatLng(it.lat, it.lon) }
            ?: coordenadaInicio

        val catalogo = catalogoPorId
        val cache = etaCache
        val institucional = servicios.institucional()
        val sinEmpresa = L.t("Empresa no disponible", "Carrier unavailable")
        val colorBase = AppPrimary
        val flota = withContext(Dispatchers.Default) {
            posiciones.mapNotNull { p ->
                ensureActive()
                val ruta = catalogo[p.routeId]
                if (institucional && ruta == null) return@mapNotNull null
                val eta = cache.minutos(p, ancla)
                BusAnimado(
                    id = "real-${p.id}",
                    linea = p.linea.ifEmpty { ruta?.linea ?: "" },
                    rutaId = p.routeId.ifEmpty { p.linea },
                    empresa = ruta?.empresa ?: sinEmpresa,
                    tipo = "Bus",
                    variante = ruta?.variante ?: "",
                    minutosLlegada = eta,
                    color = ruta?.color ?: colorBase,
                    lat = p.lat,
                    lon = p.lon,
                    heading = p.heading,
                    // Geometria VACIA: la posicion la fija cada mensaje del broker
                    // (el tick de animacion ignora los buses sin shape).
                    rutaCoordenadas = emptyList(),
                    acumulados = doubleArrayOf(0.0),
                    rumbosSegmento = doubleArrayOf(0.0),
                    longitudTotalM = 0.0,
                    distanciaM = 0.0,
                    velocidadMS = p.speed.coerceAtLeast(0.0),
                    isMovingForward = true,
                    tramoActual = 0,
                    fuente = FuenteFlota.REAL,
                    dataOrigin = p.dataOrigin,
                    simulationRunId = p.simulationRunId,
                    controlRevision = p.controlRevision,
                    scenarioOccupancy = p.scenarioOccupancy
                )
            }
        }
        val objetivoActual = destinoSeleccionado?.let { LatLng(it.lat, it.lon) } ?: coordenadaInicio
        if (cache === etaCache && visible && objetivoActual == ancla) publicarFlotaReal(flota)
    }

    private fun publicarFlotaReal(flota: List<BusAnimado>) {
        flotaBuses = flota
        // Flota viva = posiciones recientes; vacio = "ESPERANDO DATOS".
        val hayDatos = flota.isNotEmpty()
        if (hayDatos != hayPosicionesRealesRecientes) hayPosicionesRealesRecientes = hayDatos
        busesAnimados = flotaBuses
        busSeleccionado = busSeleccionado?.let { selected -> flotaBuses.firstOrNull {
            it.id == selected.id && it.rutaId == selected.rutaId && it.dataOrigin == selected.dataOrigin &&
                it.simulationRunId == selected.simulationRunId && it.controlRevision == selected.controlRevision
        } }
    }
    private fun refrescarLlegadas() {
        providerReal?.posicionesParaPresentar { colaLlegadas.trySend(it) }
    }
    fun pausarFlota() { providerReal?.pausar() }
    fun reanudarFlota() { providerReal?.reanudar() }

    // Seleccion
    fun seleccionar(destino: DestinoChip) {
        invalidarTrabajos()
        seleccion.elegir(destino)
        aplicarDestino(destino)
    }

    var inicioBusquedaMs by mutableLongStateOf(0L)
        private set
    private var camaraManual = false

    fun interrumpirRecorridoAutomatico() {
        // El gesto ya interrumpe la animación nativa. Una lectura tardía del
        // GPS no debe quitarle el control ni bloquear la siguiente pulsación.
        objetivoCamara = null
        if (priorizarUsuario) {
            // El cálculo de un viaje puede estar esperando la misma lectura.
            if (calculandoItinerario) priorizarUsuario = false else cancelarCentrado()
        }
        if (destinoSeleccionado != null) camaraManual = true
    }

    fun esperaPresentacionMs(): Long =
        esperaRestanteGuia(servicios.reloj() - inicioBusquedaMs)

    private fun aplicarDestino(destino: DestinoChip) {
        inicioBusquedaMs = servicios.reloj()
        camaraManual = false
        mensajeBusqueda = null
        textoBusqueda = destino.label
        val punto = LatLng(destino.lat, destino.lon)
        calcularRutaHacia(punto)
        // Si habrá una guía, encuadrarla una sola vez tras medir la tarjeta.
        // Sin ubicación ni guía aún se puede ver el lugar elegido.
        if (!calculandoItinerario && !mostrandoGuia) enfocarPunto(punto, 15f)
        recargarCercanas(punto)
        refrescarLlegadas()
    }

    private fun enfocarPunto(punto: LatLng, zoom: Float) {
        val objetivo = punto to zoom
        if (camaraJob?.isActive == true && objetivoCamara == objetivo) return
        camaraJob?.cancel()
        objetivoCamara = objetivo
        val token = seleccion.revision
        camaraJob = viewModelScope.launch {
            if (seleccion.vigente(token)) controlCamara.centrar(punto, zoom)
        }
    }

    //----Calculo del itinerario (puerto de calcularRutaHacia, iOS)----
    fun calcularRutaHacia(destino: LatLng) {
        itinerarioJob?.cancel()
        alternativaJob?.cancel()
        val token = seleccion.revision
        calculandoItinerario = false
        caminataDirecta = null
        val origen = userRealCoordinate
        // A un paso basta la ubicación: ir a pie no depende del feed de micros,
        // ni siquiera mientras las rutas UTP están pendientes.
        val aPie = origen != null && CaminataDirecta.convieneCaminar(origen, destino)
        // Modo Buses UTP sin feed institucional: mensaje propio, sin calculo.
        if (servicios.utpPendiente() && !aPie) {
            itinerario = null
            mensajeRuta = TransporteApp.mensajePendiente
            return
        }
        if (origen == null) {
            itinerario = null
            if (LocationService.estaAutorizado) {
                calculandoItinerario = true
                mensajeRuta = null
                solicitarPosicion()
                return
            }
            mensajeRuta = L.t(
                "Necesitamos tu ubicación para calcular la ruta. Activa la ubicación con el botón de la derecha.",
                "We need your location to calculate the route. Enable it with the button on the right."
            )
            return
        }
        itinerarioJob?.cancel()
        alternativaJob?.cancel()
        alternativas = emptyList()
        destacadas = emptyList()
        alternativasAceptadas = emptySet()
        itinerarioJob = viewModelScope.launch {
            calculandoItinerario = true
            mensajeRuta = null
            itinerario = null
            try {
                // Caminata con un rodeo largo: queda de respuesta si ningún micro sirve.
                var caminataLarga: CaminataDirecta? = null
                if (aPie) {
                    val ruta = servicios.caminar.calcular(origen, destino)
                    coroutineContext.ensureActive()
                    if (!seleccion.vigente(token)) return@launch
                    val caminata = CaminataDirecta.crear(origen, destino, ruta)
                    // Un río, una vía rápida o un muro largo pueden alargar mucho el
                    // camino. Si supera la caminata aceptada hasta un paradero, se
                    // comparan los micros como en cualquier otro destino.
                    if (caminata.metros <= TransitPlanner.RADIO_PIE_METROS || servicios.utpPendiente()) {
                        instalarCaminataDirecta(caminata)
                        return@launch
                    }
                    caminataLarga = caminata
                }
                val rutas = RecorridoVigente.catalogo(avisos, servicios.rutas())
                coroutineContext.ensureActive()
                if (!seleccion.vigente(token)) return@launch
                radioBusqueda = TransitPlanner.RADIO_PIE_METROS
                var opciones = TransitPlanner.opciones(origen, destino, rutas, radioBusqueda)
                if (opciones.alternativas.isEmpty()) {
                    radioBusqueda = 3000.0
                    opciones = TransitPlanner.opciones(origen, destino, rutas, radioBusqueda)
                }
                coroutineContext.ensureActive()
                if (!seleccion.vigente(token)) return@launch
                alternativas = opciones.alternativas
                destacadas = opciones.destacadas
                val recomendadas = opciones.destacadas.filter { TransitPlanner.Categoria.RECOMENDADA in it.categorias }.map { it.plan }
                // Tras la recomendada, con su misma preferencia: menos caminata en
                // total, subida y bajada incluidas, y con caminatas parecidas la
                // más rápida. Primero las opciones sensatas: el micro acerca al
                // destino, no da una vuelta mucho más larga que la más rápida ni
                // obliga a caminar mucho más que la que menos camina.
                val rapida = opciones.alternativas.minOfOrNull { it.viajeEstimadoSeg } ?: 0.0
                val acercan = opciones.alternativas.filter {
                    TransitPlanner.ahorraCaminata(it, origen, destino) && TransitPlanner.tiempoRazonable(it, rapida)
                }
                val menorCaminata = acercan.ifEmpty { opciones.alternativas }.minOfOrNull { it.caminataTotalMetros } ?: 0.0
                val sensatas = acercan.filter { TransitPlanner.caminataRazonable(it.caminataTotalMetros, menorCaminata) }
                    .map { it.optionID }.toSet()
                val preferidas = opciones.alternativas.sortedWith(compareBy<TransitPlanner.Plan> { it.optionID !in sensatas }
                    .then(TransitPlanner.comparadorPreferencia(menorCaminata)))
                val primeras = (recomendadas + preferidas).distinctBy { it.optionID }.take(OPCIONES_COMPROBADAS)
                // Antes de quedarse con una sugerencia que excede el límite, también
                // las demás tarjetas del resumen: una sin comprobar puede cumplir
                // aunque las primeras no.
                val tarjetas = opciones.destacadas.map { it.plan }.filter { t -> primeras.none { it.optionID == t.optionID } }
                // La comprobada con menos caminata real, por si ninguna cumple el límite.
                var sugerencia: Pair<TransitPlanner.Plan, Double>? = null
                for (candidato in primeras + tarjetas) {
                    val resuelto = TransitPlanner.conCaminatasReales(candidato, servicios.caminar)
                    coroutineContext.ensureActive()
                    if (!seleccion.vigente(token)) return@launch
                    if (!cumpleCaminata(resuelto, radioBusqueda)) {
                        if (resuelto.dentroDeLimiteTransbordo &&
                            (sugerencia == null || resuelto.caminataTotalMetros < sugerencia.first.caminataTotalMetros)) {
                            sugerencia = resuelto to candidato.caminataBoardMetros
                        }
                        quitarOpcion(candidato.optionID)
                        continue
                    }
                    instalarRecomendada(resuelto, subeMasCerca(candidato.caminataBoardMetros, sensatas))
                    // La guía ya está a la vista: las demás tarjetas se comprueban detrás.
                    calculandoItinerario = false
                    comprobarTarjetas(token, radioBusqueda)
                    return@launch
                }
                // Ninguna cumple el límite con la caminata real: mejor una sugerencia
                // con el paradero y la caminata a la vista, salvo que ir a pie hasta
                // el destino sea más corto.
                val largo = caminataLarga
                val sugerida = sugerencia
                if (sugerida != null && (largo == null || sugerida.first.caminataTotalMetros < largo.metros)) {
                    instalarRecomendada(sugerida.first, subeMasCerca(sugerida.second, sensatas))
                    mensajeRuta = L.t("Esta opción requiere más caminata de la habitual. Revisa los otros recorridos.", "This option requires more walking than usual. Check the other routes.")
                    return@launch
                }
                if (largo != null) {
                    instalarCaminataDirecta(largo.sinMicroUtil())
                    return@launch
                }
                itinerario = null
                if (!priorizarUsuario && !camaraManual) enfocarPunto(destino, 15f)
                if (alternativas.isNotEmpty()) {
                    mensajeRuta = L.t("No pudimos confirmar la ruta recomendada. Revisa Otras rutas para elegir otra línea.",
                        "We couldn't confirm the recommended route. Check Other routes to choose another line.")
                } else {
                    // Radio de busqueda del mapa: hasta 1600 m a pie en cada
                    // extremo (radioBusquedaRuta del iOS).
                    mensajeRuta = L.f(
                        "No encontramos una ruta directa ni con un transbordo con paraderos a menos de {0} m de ambos extremos. Prueba otro destino.",
                        "No direct or one-transfer route has stops within {0} m of both ends. Try another destination.",
                        radioBusqueda.toInt().toString())
                }
            } finally {
                if (isActive && seleccion.vigente(token)) calculandoItinerario = false
            }
        }
    }

    /// Guía a pie: reemplaza a las opciones en micro y encuadra el camino.
    private fun instalarCaminataDirecta(caminata: CaminataDirecta) {
        alternativas = emptyList()
        destacadas = emptyList()
        alternativasAceptadas = emptySet()
        itinerario = null
        mensajeRuta = null
        caminataDirecta = caminata
        solicitarEncuadre()
    }

    var enfoqueItinerarioTick by mutableIntStateOf(0)
        private set
    private var ultimoEncuadre = 0

    private fun solicitarEncuadre() {
        if (priorizarUsuario || camaraManual) return
        camaraJob?.cancel()
        enfoqueItinerarioTick++
    }

    // La vista ya aplicó los márgenes de la tarjeta. Esperar a que Google
    // Maps termine el encuadre antes de contar la pausa de lectura.
    suspend fun encuadrarGuia(tick: Int, animar: Boolean): Boolean {
        if (tick != enfoqueItinerarioTick || tick == ultimoEncuadre || priorizarUsuario || camaraManual) return false
        val puntos = itinerario?.let(TransitPlanner::puntosCombinados) ?: caminataDirecta?.coordenadas ?: return false
        ultimoEncuadre = tick
        if (animar) controlCamara.encuadrar(puntos) else controlCamara.encuadrarSinAnimacion(puntos)
        return animar && !camaraManual && !priorizarUsuario && tick == enfoqueItinerarioTick && itinerario != null
    }

    /// Tras ver el recorrido completo, acerca la cámara a la persona y a su
    /// caminata hasta el paradero de subida, como el botón de ubicación (iOS
    /// aa4462d). `anchoDp` y `altoLibreDp` miden la franja libre del mapa,
    /// entre la cabecera y la tarjeta de la ruta.
    fun enfocarCaminataSubida(anchoDp: Float, altoLibreDp: Float) {
        if (priorizarUsuario || camaraManual) return
        val plan = itinerario ?: return
        val usuario = userRealCoordinate ?: return
        val (centro, zoom) = encuadreCaminataSubida(listOf(usuario) + plan.walkToBoard + plan.board.coordinate,
            anchoDp, altoLibreDp)
        camaraJob?.cancel()
        objetivoCamara = null
        val token = seleccion.revision
        camaraJob = viewModelScope.launch {
            if (seleccion.vigente(token)) controlCamara.acercar(centro, zoom, 950)
        }
    }

    // Selecciona un lugar que llega de fuera del mapa (router.destinoPendiente,
    // p.ej. zonas de Seguridad). Se trata como si el usuario lo hubiera buscado
    // manualmente: mismo flujo de seleccionar(DestinoChip).
    fun seleccionarLugarExterno(titulo: String, lat: Double, lon: Double) {
        seleccionar(
            DestinoChip(
                id = "ext|$titulo|$lat|$lon".hashCode(),
                label = titulo,
                icon = Icons.Filled.Place,
                lat = lat,
                lon = lon
            )
        )
    }

    fun guardarDestino(destino: DestinoReciente, resultado: (Boolean) -> Unit) {
        modificarDestinos(resultado) { actuales ->
            if (actuales.any { destino.coincide(it) }) actuales
            else actuales + LugarGuardado(nombre = destino.nombre, direccion = destino.detalle,
                categoria = CategoriaLugar.OTRO, lat = destino.lat, lon = destino.lon)
        }
    }

    fun quitarDestino(lugar: LugarGuardado, resultado: (Boolean) -> Unit) {
        modificarDestinos(resultado) { actuales -> actuales.filterNot { it.id == lugar.id && !it.esFijo } }
    }

    // La escritura pertenece al mapa y puede terminar aunque la hoja ya se haya cerrado.
    private fun modificarDestinos(resultado: (Boolean) -> Unit,
                                  cambiar: (List<LugarGuardado>) -> List<LugarGuardado>) {
        viewModelScope.launch {
            val correcto = try {
                LugaresStore.modificar(cambiar)
                !LugaresStore.datosInvalidos.value
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            resultado(correcto)
        }
    }

    fun buscarTexto(texto: String) {
        val t = texto.trim()
        if (t.isEmpty()) return
        // 1. Coincidencia directa con un chip.
        destinos.firstOrNull { it.label.lowercase().contains(t.lowercase()) }
            ?.let { seleccionar(it); return }
        // 2. Sugerencia ya cargada en el dropdown.
        sugerencias.firstOrNull()?.let { seleccionarSugerencia(it); return }
        // 3. Consulta directa con identidad de selección.
        val token = invalidarTrabajos()
        busquedaJob = viewModelScope.launch {
            val resultado = if (ConectividadService.soloDatosLocales) {
                BusquedaLocalDestinos.buscar(t, userRealCoordinate ?: coordenadaInicio).firstOrNull()?.let {
                    PlacesService.Resultado.Exito(it.nombre, it.lat, it.lon)
                } ?: PlacesService.Resultado.SinResultados
            } else servicios.buscar(t)
            when (val r = resultado) {
                is PlacesService.Resultado.Exito -> {
                    val chip = DestinoChip(("ext|" + r.nombre + "|" + r.lat + "|" + r.lon).hashCode(), r.nombre, Icons.Filled.Place, r.lat, r.lon)
                    if (seleccion.aceptar(token, chip)) aplicarDestino(chip)
                }
                else -> if (seleccion.vigente(token)) {
                    mensajeBusqueda = when (r) {
                        PlacesService.Resultado.SinConfiguracion -> L.t("Configura la búsqueda en Perfil → Conexión de transporte.", "Set up search in Profile → Transport connection.")
                        PlacesService.Resultado.NoAutorizado -> L.t("No se pudo autorizar el servicio de búsqueda.", "The search service could not be authorized.")
                        PlacesService.Resultado.Error -> L.t("No se pudo buscar. Revisa tu conexión e inténtalo de nuevo.", "Search failed. Check your connection and try again.")
                        else -> L.t("No encontramos ese lugar en el área de servicio.", "That place was not found in the service area.")
                    }
                }
            }
        }
    }

    fun limpiar() {
        invalidarTrabajos()
        textoBusqueda = ""
        mensajeBusqueda = null
        seleccion.limpiar()
        limpiarSugerencias()
        detenerAnimacion()
        flotaBuses = emptyList()
        busesAnimados = emptyList()
        busSeleccionado = null
        itinerarioJob?.cancel()
        alternativaJob?.cancel()
        alternativas = emptyList()
        destacadas = emptyList()
        alternativasAceptadas = emptySet()
        itinerario = null
        caminataDirecta = null
        mensajeRuta = null
        calculandoItinerario = false
        refrescarLlegadas()
        // Sin destino: volver a la referencia vigente (campus o sede).
        recargarCercanas(coordenadaInicio)
        enfocarPunto(coordenadaInicio, 14f)
    }

    // Carga las rutas cercanas a un punto: prueba 400 m y, si no encuentra,
    // amplía a 800 m para evitar "sin rutas" cuando el punto quedó algo lejos
    // del recorrido real. La flota se reconstruye sobre esas lineas.
    private fun recargarCercanas(punto: LatLng, reintentar: Boolean = false) {
        cercanasJob?.cancel()
        val token = seleccion.revision
        val carga = cargaPanel.invalidar()
        cargandoCatalogo = !servicios.utpPendiente()
        errorCatalogo = false
        cercanasJob = viewModelScope.launch {
            try {
                if (reintentar) servicios.reintentarCatalogo()
                actualizarRutasCercanas(punto, token, carga)
                if (cargaPanel.vigente(carga) && seleccion.vigente(token)) errorCatalogo = !servicios.utpPendiente() && servicios.falloCatalogo()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) {
                if (cargaPanel.vigente(carga) && seleccion.vigente(token)) { errorCatalogo = true; rutasCercanas = emptyList() }
            } finally { if (cargaPanel.vigente(carga)) cargandoCatalogo = false }
        }
    }
    fun reintentarCatalogo() = recargarCercanas(destinoSeleccionado?.let { LatLng(it.lat, it.lon) } ?: coordenadaInicio, true)

    private suspend fun actualizarRutasCercanas(punto: LatLng, token: Long, carga: Long) {
        // Buses UTP sin feed: sin líneas, sin flota ("Rutas próximamente").
        if (servicios.utpPendiente()) {
            rutasCercanas = emptyList()
            return
        }
        var rutas = servicios.cercanas(punto, 400.0)
        if (rutas.isEmpty()) {
            rutas = servicios.cercanas(punto, 800.0)
        }
        rutas = RecorridoVigente.catalogo(avisos, rutas)
            .filter { it.id.isNotEmpty() && it.shape.size >= 2 }
            .distinctBy { it.id }
        if (!seleccion.vigente(token) || !cargaPanel.vigente(carga)) return
        rutasCercanas = rutas
        // La flota SIMULADA nace de estas lineas; si la REAL (MQTT) tiene el
        // control, el resultado simulado no debe pisarla (regla del iOS).
        if (providerReal == null) {
            reconstruirFlota(rutas, punto)
        }
    }

    // TODO(fase-mejoras-futuras): en iOS el mapa principal no dibuja el shape de una
    // línea específica (solo la ruta de navegación al destino, vía Directions). Si en el
    // futuro se quiere mostrar el recorrido de una línea elegida directamente aquí, retomar
    // desde el historial de este archivo (se implementó y luego se revirtió a propósito).

    //----Simulacion de la flota (puerto del MapaViewModel.swift, rama 3D-BUS)----

    /// Reconstruye la flota a partir de las lineas que pasan cerca del ancla:
    /// un bus por linea, nacido repartido por el corredor alrededor del punto.
    private suspend fun reconstruirFlota(rutas: List<RutaGTFS>, ancla: LatLng) {
        detenerAnimacion()
        busSeleccionado = null
        flotaBuses = if (rutas.sumOf { it.shape.size } > 500)
            withContext(Dispatchers.Default) { busesDesde(rutas, ancla) }
        else busesDesde(rutas, ancla)
        ultimasPublicadas = emptyList()
        publicarSiCambio(forzar = true)
        if (visible && flotaBuses.isNotEmpty()) iniciarAnimacion()
    }

    private fun busesDesde(rutas: List<RutaGTFS>, ancla: LatLng): List<BusAnimado> {
        val n = rutas.size.coerceAtLeast(1)
        return rutas.mapIndexedNotNull { index, ruta ->
            // 480 puntos (mejora intencional sobre los 240 del iOS): cuerdas de
            // ~18 m que siguen las curvas reales del feed sin cortar esquinas.
            val shape = PolylineMatching.decimate(ruta.shape, 480)
            if (shape.size < 2) return@mapIndexedNotNull null
            val acumulados = PolylineMatching.distanciasAcumuladas(shape)
            val total = acumulados.last()
            if (total <= 0.0) return@mapIndexedNotNull null

            // Rumbo de cada segmento (sentido forward). -1 = segmento degenerado.
            val rumbos = DoubleArray(shape.size - 1)
            for (i in rumbos.indices) {
                rumbos[i] = PolylineMatching.headingDegrees(shape[i], shape[i + 1])
            }

            // Nacimiento repartido por el corredor: waypoint mas cercano al
            // ancla + offsets escalonados por fracciones de Fibonacci (+-1.8 km)
            // + jitter aleatorio, envuelto modulo la longitud total. Las lineas
            // que comparten avenida quedan escalonadas, no amontonadas.
            var idxAncla = 0
            var minD = Double.MAX_VALUE
            for (i in shape.indices) {
                val d = GTFSRepository.distanciaMetros(shape[i], ancla)
                if (d < minD) { minD = d; idxAncla = i }
            }
            val fraccion = ((index + 1) * 0.6180339887) % 1.0
            val offsetM = (fraccion - 0.5) * 3600.0
            val jitter = Random.nextDouble(-120.0, 120.0)
            val nacimiento = (((acumulados[idxAncla] + offsetM + jitter) % total) + total) % total

            val velocidad = Random.nextDouble(7.0, 12.0)   // 25-43 km/h urbanos
            val haciaAdelante = Random.nextBoolean()

            // ETA simulado: derivado del headway del feed y el orden de la linea.
            val paso = max(1.0, ruta.headwayMin / n.toDouble())
            val minutos = max(1, (2 + index * paso).roundToInt())

            val p = proyectarEnShape(shape, acumulados, rumbos, nacimiento, haciaAdelante, 0)
            BusAnimado(
                id = "simulated-${ruta.id}",
                linea = ruta.linea,
                rutaId = ruta.id,
                empresa = ruta.empresa,
                tipo = "Bus",
                variante = ruta.variante,
                minutosLlegada = minutos,
                color = ruta.color,
                lat = p.lat,
                lon = p.lon,
                heading = p.heading,
                rutaCoordenadas = shape,
                acumulados = acumulados,
                rumbosSegmento = rumbos,
                longitudTotalM = total,
                distanciaM = nacimiento,
                velocidadMS = velocidad,
                isMovingForward = haciaAdelante,
                tramoActual = p.tramo
            )
        }
    }

    /// Interpolacion dentro del segmento donde cae `distancia` (busqueda
    /// incremental desde `tramoInicial`, no desde cero). El rumbo se
    /// INTERPOLA del segmento actual hacia el siguiente conforme avanza:
    /// el bus gira gradualmente al entrar en una curva en vez de mantenerse
    /// estatico y saltar 90 de golpe en la esquina.
    private data class PosicionInterpolada(
        val lat: Double,
        val lon: Double,
        val heading: Double,
        val tramo: Int
    )

    private fun proyectarEnShape(
        shape: List<LatLng>,
        acumulados: DoubleArray,
        rumbos: DoubleArray,
        distancia: Double,
        haciaAdelante: Boolean,
        tramoInicial: Int
    ): PosicionInterpolada {
        var i = tramoInicial.coerceIn(0, shape.size - 2)
        while (i < shape.size - 2 && distancia > acumulados[i + 1]) i++
        while (i > 0 && distancia < acumulados[i]) i--
        val a = acumulados[i]
        val b = acumulados[i + 1]
        val f = if (b > a) ((distancia - a) / (b - a)).coerceIn(0.0, 1.0) else 0.0
        val lat = shape[i].latitude + (shape[i + 1].latitude - shape[i].latitude) * f
        val lon = shape[i].longitude + (shape[i + 1].longitude - shape[i].longitude) * f

        val hActual = rumbos[i]
        val hSiguiente = if (i + 1 < rumbos.size) rumbos[i + 1] else hActual
        val rumboForward = when {
            hActual >= 0 && hSiguiente >= 0 -> lerpAngulo(hActual, hSiguiente, f)
            hActual >= 0 -> hActual
            hSiguiente >= 0 -> hSiguiente
            else -> -1.0
        }
        // La vuelta (rebote en el extremo) invierte el sentido de la marcha.
        val heading = if (haciaAdelante) rumboForward else ((rumboForward + 180.0) % 360.0)

        return PosicionInterpolada(lat, lon, heading, i)
    }

    /// Interpolacion de rumbos por el camino corto (maneja el salto 359->0:
    /// girar de 350 a 10 debe ser +20, no -340).
    private fun lerpAngulo(desde: Double, hasta: Double, t: Double): Double {
        val delta = ((hasta - desde + 540.0) % 360.0) - 180.0
        return (((desde + delta * t) % 360.0) + 360.0) % 360.0
    }

    /// Avanza la flota `dt` segundos y REBOTA en los extremos del recorrido
    /// (ida y vuelta por el mismo corredor, sin saltos ni congelamiento).
    /// Los buses REALES traen geometria vacia: el tick los ignora (la
    /// posicion la fija cada mensaje del broker).
    private fun actualizarPosicionBuses(dt: Double) {
        if (flotaBuses.isEmpty()) return
        flotaBuses = flotaBuses.map { bus ->
            if (bus.rutaCoordenadas.size < 2) return@map bus   // bus real
            var haciaAdelante = bus.isMovingForward
            var distancia = bus.distanciaM + bus.velocidadMS * dt * (if (haciaAdelante) 1.0 else -1.0)
            if (distancia >= bus.longitudTotalM) {
                distancia = bus.longitudTotalM
                haciaAdelante = false
            } else if (distancia <= 0.0) {
                distancia = 0.0
                haciaAdelante = true
            }
            val p = proyectarEnShape(bus.rutaCoordenadas, bus.acumulados, bus.rumbosSegmento, distancia, haciaAdelante, bus.tramoActual)
            bus.copy(
                lat = p.lat,
                lon = p.lon,
                heading = p.heading,
                distanciaM = distancia,
                isMovingForward = haciaAdelante,
                tramoActual = p.tramo
            )
        }
        publicarSiCambio()
    }

    /// Publica la instantanea solo si algun bus se movio >= 1.5 m o cambio de
    /// sentido: sin esto, el mapa recompondria 20 veces por segundo.
    private fun publicarSiCambio(forzar: Boolean = false) {
        if (!forzar && flotaBuses.size == ultimasPublicadas.size) {
            val movio = flotaBuses.indices.any { i ->
                val nueva = flotaBuses[i]
                val vieja = ultimasPublicadas[i]
                nueva.isMovingForward != vieja.isMovingForward ||
                        GTFSRepository.distanciaMetros(LatLng(nueva.lat, nueva.lon), LatLng(vieja.lat, vieja.lon)) >= 1.5
            }
            if (!movio) return
        }
        busesAnimados = flotaBuses
        ultimasPublicadas = flotaBuses
    }

    // Bucle de animacion a 20 Hz con dt real (cap 1 s tras pausas largas).
    private fun iniciarAnimacion() {
        detenerAnimacion()
        if (!visible || fuenteFlota != FuenteFlota.SIMULADA) return
        var ultimoTick: Long? = null
        animacionJob = viewModelScope.launch {
            while (isActive) {
                delay(50)
                val ahora = servicios.reloj()
                val dt = ultimoTick?.let { ((ahora - it) / 1000.0).coerceAtMost(1.0) } ?: 0.0
                ultimoTick = ahora
                actualizarPosicionBuses(dt)
            }
        }
    }

    fun detenerAnimacion() {
        animacionJob?.cancel()
        animacionJob = null
    }

    /// Reanuda la flota y el GPS al volver a la pantalla. El ViewModel
    /// SOBREVIVE a la navegacion (la flota queda intacta), pero el bucle se
    /// detiene en onDispose al irse a otra pestaña (bateria); al recomponer
    /// la pantalla hay que encenderlo otra vez. Idempotente.
    fun pausarPantalla() {
        visible = false
        cargaPanel.invalidar()
        cargandoCatalogo = false
        // Retiene la selección y el plan; el próximo fix verificará el origen actual.
        seleccion.invalidar()
        busquedaJob?.cancel(); cercanasJob?.cancel(); camaraJob?.cancel()
        itinerarioJob?.cancel(); alternativaJob?.cancel(); limpiarSugerencias()
        calculandoItinerario = false; seleccionandoAlternativa = false
        detenerAnimacion()
        detenerGPS()
        pausarFlota()
    }

    fun reanudar() {
        visible = true
        reanudarFlota()
        refrescarLlegadas()
        if (rutasCercanas.isEmpty() && cercanasJob?.isActive != true) recargarCercanas(destinoSeleccionado?.let { LatLng(it.lat, it.lon) } ?: coordenadaInicio)
        if (fuenteFlota == FuenteFlota.SIMULADA && flotaBuses.isNotEmpty() && animacionJob?.isActive != true) {
            iniciarAnimacion()
        }
        iniciarGPS()
        if (!mostrandoGuia && !calculandoItinerario && userRealCoordinate == null) {
            destinoSeleccionado?.let { calcularRutaHacia(LatLng(it.lat, it.lon)) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        detenerAnimacion()
        detenerGPS()
        // La suscripcion a la flota real se corta con la pantalla (bateria/red).
        flotaRealJob?.cancel()
        providerReal?.stop()
        colaLlegadas.close()
    }
}

// El cálculo y la animación del bus avanzan a la vez. Una búsqueda lenta
// nunca recibe una segunda espera al entregar el resultado.
internal fun esperaRestanteGuia(transcurridoMs: Long): Long =
    (1_900L - transcurridoMs.coerceAtLeast(0L)).coerceAtLeast(0L)

private const val VIGENCIA_GPS_MS = 20_000L

/** Acercamiento del botón de ubicación: el acercamiento automático nunca pasa de él. */
internal const val ZOOM_PERSONA = 16f

/// La persona y su caminata hasta la subida (encuadreCaminataSubida de iOS).
/// Parte del alcance del botón de ubicación y solo se abre lo necesario para
/// que el paradero quede a la vista: la caminata ocupa como mucho tres cuartos
/// del ancho y el 80 % de la franja libre del mapa, centrada en ella. En iOS
/// esa franja es el 40 % del alto de la pantalla al 62 %; en Android el
/// contentPadding del mapa ya la deja libre entre la cabecera y la tarjeta.
internal fun encuadreCaminataSubida(puntos: List<LatLng>, anchoDp: Float, altoLibreDp: Float,
                                    zoomMaximo: Float = ZOOM_PERSONA): Pair<LatLng, Float> {
    fun mundoX(p: LatLng) = (p.longitude + 180.0) / 360.0 * 256.0
    fun mundoY(p: LatLng): Double {
        val seno = kotlin.math.sin(Math.toRadians(p.latitude)).coerceIn(-0.9999, 0.9999)
        return (0.5 - kotlin.math.ln((1 + seno) / (1 - seno)) / (4 * Math.PI)) * 256.0
    }
    val xs = puntos.map(::mundoX)
    val ys = puntos.map(::mundoY)
    val minX = xs.minOrNull() ?: 0.0; val maxX = xs.maxOrNull() ?: 0.0
    val minY = ys.minOrNull() ?: 0.0; val maxY = ys.maxOrNull() ?: 0.0
    // Sin medidas todavía: un teléfono en vertical.
    val ancho = if (anchoDp > 0f) anchoDp.toDouble() else 390.0
    val alto = if (altoLibreDp > 0f) altoLibreDp.toDouble() else 400.0
    fun ajuste(espacio: Double, tramo: Double) =
        if (tramo > 0) kotlin.math.log2(espacio / tramo) else Double.POSITIVE_INFINITY
    val zoom = minOf(zoomMaximo.toDouble(), ajuste(0.75 * ancho, maxX - minX), ajuste(0.80 * alto, maxY - minY))
    val cx = (minX + maxX) / 2
    val cy = (minY + maxY) / 2
    val n = Math.PI * (1 - 2 * cy / 256.0)
    val centro = LatLng(Math.toDegrees(kotlin.math.atan(kotlin.math.sinh(n))), cx / 256.0 * 360.0 - 180.0)
    return centro to zoom.toFloat()
}
