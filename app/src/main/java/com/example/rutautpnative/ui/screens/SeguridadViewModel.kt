package com.example.rutautpnative.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.rutautpnative.data.ComunidadDatos
import com.example.rutautpnative.data.LugaresStore
import com.example.rutautpnative.data.SeguridadTilesStore
import com.example.rutautpnative.data.gtfs.GTFSRepository
import com.example.rutautpnative.data.gtfs.RutaGTFS
import com.example.rutautpnative.data.places.PlacesService
import com.example.rutautpnative.model.LugarGuardado
import com.example.rutautpnative.model.ReporteComunidad
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

//----Eventos de búsqueda de zonas de referencia----
// Se emiten una sola vez por búsqueda; los consume la pantalla.
sealed class ZonaEvento {
    data class Exito(val titulo: String, val lat: Double, val lon: Double) : ZonaEvento()
    object SinResultados : ZonaEvento()
    object Fallo : ZonaEvento()
}

//----Voto del usuario en una publicación de Comunidad----
enum class VotoComunidad { UTIL, NO_UTIL }

//----Modelo de vista de Seguridad----
// Expone el catálogo GTFS para calcular el conteo de paraderos iluminados,
// y los tiles de lugares que se muestran en la sección "Lugares Guardados".
class SeguridadViewModel : ViewModel() {

    private val _rutas = MutableStateFlow<List<RutaGTFS>>(emptyList())
    val rutas: StateFlow<List<RutaGTFS>> = _rutas.asStateFlow()

    //----Tiles de lugares----
    // Todos los lugares de LugaresStore (para el sheet con checkboxes).
    private val _lugares = MutableStateFlow<List<LugarGuardado>>(emptyList())
    val lugares: StateFlow<List<LugarGuardado>> = _lugares.asStateFlow()

    // Preferencias de "cuáles mostrar aquí": elegidos (null = nunca personalizó) y orden.
    private val _elegidos = MutableStateFlow<List<String>?>(null)
    val elegidos: StateFlow<List<String>?> = _elegidos.asStateFlow()

    private val _orden = MutableStateFlow<List<String>>(emptyList())
    val orden: StateFlow<List<String>> = _orden.asStateFlow()

    // Lista final de tiles: UTP primero, luego los elegidos (o los 2 primeros por defecto).
    private val _tiles = MutableStateFlow<List<LugarGuardado>>(emptyList())
    val tiles: StateFlow<List<LugarGuardado>> = _tiles.asStateFlow()

    //----Búsqueda de zonas de referencia (declaraciones)----
    private val _zonaEventos = MutableSharedFlow<ZonaEvento>()
    val zonaEventos: SharedFlow<ZonaEvento> = _zonaEventos.asSharedFlow()

    private var busquedaZonaJob: Job? = null

    //----Comunidad (declaraciones)----
    // Votos del usuario, SOLO en memoria (como en iOS: demo de sesión, no se
    // persiste). Se inician con los que vienen pre-marcados en el dato.
    private val _votosComunidad = MutableStateFlow(
        ComunidadDatos.publicaciones.filter { it.utilMarcado }
            .associate { it.id to VotoComunidad.UTIL }
    )
    val votosComunidad: StateFlow<Map<UUID, VotoComunidad>> = _votosComunidad.asStateFlow()

    // Reportes y publicaciones ocultas: misma vida que los votos (la sesión).
    private val _reportes = MutableStateFlow<Map<UUID, ReportePublicacion>>(emptyMap())
    val reportes: StateFlow<Map<UUID, ReportePublicacion>> = _reportes.asStateFlow()
    private val _ocultas = MutableStateFlow<Set<UUID>>(emptySet())
    val ocultas: StateFlow<Set<UUID>> = _ocultas.asStateFlow()

    fun reportar(id: UUID, reporte: ReportePublicacion, ocultar: Boolean) {
        _reportes.value = _reportes.value + (id to reporte)
        if (ocultar) _ocultas.value = _ocultas.value + id
    }

    fun retirarReporte(id: UUID) {
        _reportes.value = _reportes.value - id
        _ocultas.value = _ocultas.value - id
    }

    /// Vuelve a mostrar en el feed una publicación reportada; el reporte sigue.
    fun mostrar(id: UUID) { _ocultas.value = _ocultas.value - id }

    //----Comentarios añadidos: viven en la sesión, como en iOS----
    private val _comentarios = MutableStateFlow<Map<UUID, List<String>>>(emptyMap())
    val comentarios: StateFlow<Map<UUID, List<String>>> = _comentarios.asStateFlow()

    fun comentariosAgregados(id: UUID): List<String> = _comentarios.value[id].orEmpty()

    /** Hasta 300 caracteres; un comentario vacío no se añade. */
    fun agregarComentario(id: UUID, texto: String): Boolean {
        val limpio = texto.trim().take(300)
        if (limpio.isEmpty()) return false
        _comentarios.value = _comentarios.value + (id to (comentariosAgregados(id) + limpio))
        return true
    }

    //----Carga del catálogo para Paraderos (estados de iOS)----
    private val _cargandoParaderos = MutableStateFlow(true)
    val cargandoParaderos: StateFlow<Boolean> = _cargandoParaderos.asStateFlow()
    private val _errorParaderos = MutableStateFlow<String?>(null)
    val errorParaderos: StateFlow<String?> = _errorParaderos.asStateFlow()

    /** El fallo se muestra y solo «Reintentar» pide una carga nueva. */
    fun cargarRutas(reintentar: Boolean = false) {
        viewModelScope.launch {
            _cargandoParaderos.value = true
            _errorParaderos.value = null
            val resultado = GTFSRepository.resultadoRutas(reintentar)
            if (resultado is com.example.rutautpnative.data.gtfs.ResultadoCatalogo.Disponible) _rutas.value = resultado.rutas
            else _errorParaderos.value = com.example.rutautpnative.ui.idioma.L.t("No se pudieron cargar las rutas. Vuelve a intentarlo.", "Couldn't load routes. Try again.")
            _cargandoParaderos.value = false
        }
    }

    init {
        cargarRutas()
        viewModelScope.launch {
            _elegidos.value = SeguridadTilesStore.leerElegidos()
            _orden.value = SeguridadTilesStore.leerOrden()
            // La sede elegida ocupa la fila fija (fc8563a de iOS).
            kotlinx.coroutines.flow.combine(
                LugaresStore.observar(),
                androidx.compose.runtime.snapshotFlow { com.example.rutautpnative.data.gtfs.TransporteApp.sedeSeleccionada }
            ) { guardados, sede -> com.example.rutautpnative.model.destinosGuardados(guardados, sede) }.collect { nuevos ->
                _lugares.value = nuevos
                _tiles.value = SeguridadTilesStore.reconstruir(nuevos, _elegidos.value, _orden.value)
            }
        }
    }

    //----Búsqueda de zonas de referencia (Places Text Search)----
    // buscarZona del port iOS: "{zona}, Trujillo, Perú" contra Places Text Search.
    // Si el usuario toca otra zona antes de que termine, la búsqueda anterior se
    // cancela y su respuesta se descarta (el job cancelado nunca emite).
    fun buscarZona(nombreZona: String) {
        busquedaZonaJob?.cancel()
        busquedaZonaJob = viewModelScope.launch {
            val resultado = PlacesService.buscarTexto("$nombreZona, Trujillo, Perú")
            val evento = when (resultado) {
                is PlacesService.Resultado.Exito -> ZonaEvento.Exito(resultado.nombre, resultado.lat, resultado.lon)
                PlacesService.Resultado.SinResultados -> ZonaEvento.SinResultados
                PlacesService.Resultado.Error, PlacesService.Resultado.SinConfiguracion, PlacesService.Resultado.NoAutorizado -> ZonaEvento.Fallo
            }
            _zonaEventos.emit(evento)
        }
    }

    //----Comunidad: votos de sesión----

    //----Votar: tocar el mismo voto lo retira; tocar el contrario lo cambia----
    fun votar(id: UUID, voto: VotoComunidad) {
        val mapa = _votosComunidad.value.toMutableMap()
        if (mapa[id] == voto) mapa.remove(id) else mapa[id] = voto
        _votosComunidad.value = mapa
    }

    //----Contadores mostrados: base ± 1 según el voto actual del usuario----
    // (los pre-marcados ya traían la marca del usuario contada en su base).
    fun utilesMostrados(r: ReporteComunidad): Int =
        r.utiles + (if (_votosComunidad.value[r.id] == VotoComunidad.UTIL) 1 else 0) -
            (if (r.utilMarcado) 1 else 0)

    fun noUtilesMostrados(r: ReporteComunidad): Int =
        r.dislikes + (if (_votosComunidad.value[r.id] == VotoComunidad.NO_UTIL) 1 else 0)

    //----Al salir de la pantalla se descarta la búsqueda de zona en curso----
    fun pausarPantalla() { busquedaZonaJob?.cancel() }
}
