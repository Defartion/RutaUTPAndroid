package com.example.rutautpnative.ui.screens.mapa

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rutautpnative.R
import com.example.rutautpnative.data.SedeTrabajoStore
import com.example.rutautpnative.data.gtfs.TransporteApp
import com.example.rutautpnative.model.CatalogoSedesTrabajo
import com.example.rutautpnative.model.SedeTrabajo
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*
import com.example.rutautpnative.ui.theme.TematicaEmpresa

/** Logos del selector de iOS. La tinta sigue el tema, no la marca. */
@Composable
internal fun LogoEmpresa(empresa: TematicaEmpresa, modifier: Modifier = Modifier) {
    val recurso = when (empresa) {
        TematicaEmpresa.UTP -> R.drawable.logo_empresa_utp
        TematicaEmpresa.INTERBANK -> R.drawable.logo_empresa_interbank
        TematicaEmpresa.POPEYES -> R.drawable.logo_empresa_popeyes
        TematicaEmpresa.PLAZA_VEA -> R.drawable.logo_empresa_plaza_vea
        TematicaEmpresa.CINEPLANET -> R.drawable.logo_empresa_cineplanet
        TematicaEmpresa.INNOVA_SCHOOLS -> R.drawable.logo_empresa_innova_schools
        TematicaEmpresa.INKAFARMA -> R.drawable.logo_empresa_inkafarma
        TematicaEmpresa.MIFARMA -> R.drawable.logo_empresa_mifarma
        TematicaEmpresa.BEMBOS -> R.drawable.logo_empresa_bembos
        TematicaEmpresa.DON_BELISARIO -> R.drawable.logo_empresa_don_belisario
    }
    val modoOscuro = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Image(
        painter = painterResource(recurso),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit,
        colorFilter = ColorFilter.tint(if (modoOscuro) Color.White else Color.Black)
    )
}

/// Enlace a la sede en Google Maps (googleMapsURL de iOS).
internal val SedeTrabajo.enlaceGoogleMaps: String
    get() {
        val consulta = if (googlePlaceID.isEmpty()) "$lat,$lon" else "$nombre, $direccion"
        val base = "https://www.google.com/maps/search/?api=1&query=" + android.net.Uri.encode(consulta)
        return if (googlePlaceID.isEmpty()) base else base + "&query_place_id=" + android.net.Uri.encode(googlePlaceID)
    }

/// Fila «Seleccionar empresa» de Ajustes (SelectorEmpresa de iOS fc8563a): una
/// sola entrada confirma la empresa y la sede que comparten el perfil y el mapa.
@Composable
fun SelectorEmpresa(onAbrir: () -> Unit, modifier: Modifier = Modifier) {
    val empresa = TematicaEmpresaStore.seleccion
    val sede = TransporteApp.sedeSeleccionada
    val resumen = sede?.takeIf { it.tematica == empresa }?.nombre
        ?: (empresa.nombre + " · " + L.t("Sin sede elegida", "No workplace selected"))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceContainerLow)
            .clickable(onClickLabel = L.t("Muestra las empresas y sus sedes", "Shows companies and their workplaces")) { onAbrir() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = L.t("Seleccionar empresa", "Select company")
                stateDescription = resumen
            }
    ) {
        Box(
            Modifier.size(width = 64.dp, height = 50.dp).clip(RoundedCornerShape(10.dp))
                .background(PaletasEmpresa.paleta(empresa).colorMarca.copy(alpha = 0.12f)).padding(7.dp),
            contentAlignment = Alignment.Center
        ) { LogoEmpresa(empresa, Modifier.fillMaxSize()) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(L.t("Seleccionar empresa", "Select company"), style = BodyMdMedium, color = OnSurface)
            Text(resumen, style = BodySm, color = OnSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

/// «Seleccionar empresa» → «Seleccionar sede» (EmpresasSheet y SedeTrabajoSheet
/// de iOS). La empresa es un borrador hasta confirmar una sede o elegir
/// continuar sin ella.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectorTematicasSheet(onCerrar: () -> Unit) {
    var busqueda by remember { mutableStateOf("") }
    var empresaParaSede by remember { mutableStateOf<TematicaEmpresa?>(null) }

    ModalBottomSheet(
        onDismissRequest = onCerrar, containerColor = AppBackground,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        androidx.activity.compose.BackHandler(enabled = empresaParaSede != null) { empresaParaSede = null }
        val empresa = empresaParaSede
        if (empresa != null) {
            ContenidoSedeTrabajo(empresa, onVolver = { empresaParaSede = null }, onCerrar = onCerrar)
        } else {
            ContenidoTematicas(busqueda = busqueda, onBusqueda = { busqueda = it }, onElegir = { empresaParaSede = it }, onCerrar = onCerrar)
        }
    }
}

@Composable
internal fun ContenidoTematicas(
    busqueda: String,
    onBusqueda: (String) -> Unit,
    onElegir: (TematicaEmpresa) -> Unit,
    onCerrar: () -> Unit
) {
    val elegida = TematicaEmpresaStore.seleccion
    val textoGrande = LocalDensity.current.fontScale >= 1.5f
    val consulta = busqueda.trim()
    val opciones = TematicaEmpresa.todas.filter {
        consulta.isEmpty() || it.nombre.contains(consulta, ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.94f)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                L.t("Seleccionar empresa", "Select company"),
                style = HeadlineSm, color = OnSurface,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            if (textoGrande) {
                IconButton(onClick = onCerrar) { Icon(Icons.Filled.Close, L.t("Cerrar", "Close"), tint = OnSurface) }
            } else {
                TextButton(onClick = onCerrar) { Text(L.t("Cerrar", "Close")) }
            }
        }
        Spacer(Modifier.height(8.dp))
        TextField(
            value = busqueda,
            onValueChange = onBusqueda,
            placeholder = { Text(L.t("Buscar empresa", "Search company"), style = BodyMd) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp)) },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = SurfaceContainerLow,
                unfocusedContainerColor = SurfaceContainerLow,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
        )
        LazyVerticalGrid(
            columns = if (textoGrande) GridCells.Fixed(1) else GridCells.Adaptive(144.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (opciones.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(L.t("No encontramos esa empresa.", "No matching company."), style = BodySm, color = OnSurfaceVariant)
                }
            } else {
                items(opciones, key = { it.id }) { opcion ->
                    TarjetaTematica(empresa = opcion, elegida = elegida == opcion, onClick = { onElegir(opcion) })
                }
            }
        }
    }
}

@Composable
private fun TarjetaTematica(empresa: TematicaEmpresa, elegida: Boolean, onClick: () -> Unit) {
    val forma = RoundedCornerShape(16.dp)
    val color = PaletasEmpresa.paleta(empresa).colorMarca
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(SurfaceContainerLowest)
            .background(color.copy(alpha = if (elegida) 0.13f else 0.04f))
            .then(if (elegida) Modifier.border(2.dp, AcentoInterfaz, forma) else Modifier)
            .selectable(selected = elegida, role = Role.Button) {
                com.example.rutautpnative.ui.components.AppHaptics.seleccion()
                onClick()
            }
            .heightIn(min = 68.dp)
            .padding(14.dp)
            .semantics(mergeDescendants = true) { contentDescription = empresa.nombre }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LogoEmpresa(empresa, Modifier.widthIn(max = 104.dp).height(32.dp))
            Spacer(Modifier.weight(1f))
            if (elegida) Icon(Icons.Filled.CheckCircle, null, tint = AcentoInterfaz, modifier = Modifier.size(20.dp))
        }
        Text(empresa.nombre, style = BodyMdMedium, color = OnSurface)
    }
}

/// «Seleccionar sede» (SedeTrabajoSheet de iOS): sedes verificadas en Trujillo;
/// sin sedes, se puede seleccionar la empresa sin sede.
@Composable
fun ContenidoSedeTrabajo(empresa: TematicaEmpresa, onVolver: () -> Unit, onCerrar: () -> Unit) {
    val contexto = androidx.compose.ui.platform.LocalContext.current
    var busquedaSede by remember { mutableStateOf("") }
    val sedes = CatalogoSedesTrabajo.sedes(empresa)
    val consulta = busquedaSede.trim()
    val sedesFiltradas = sedes.filter {
        consulta.isEmpty() || it.nombre.contains(consulta, ignoreCase = true) || it.direccion.contains(consulta, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.94f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onVolver) { Text(L.t("Empresas", "Companies")) }
            Text(
                L.t("Seleccionar sede", "Select workplace"),
                style = HeadlineBody, color = OnSurface, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            TextButton(onClick = onCerrar) { Text(L.t("Cerrar", "Close")) }
        }
        Spacer(Modifier.height(8.dp))
        Surface(shape = RoundedCornerShape(14.dp), color = SuperficieAgrupada) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LogoEmpresa(empresa, Modifier.size(width = 64.dp, height = 30.dp))
                    Text(empresa.nombre, style = BodyMdMedium, color = OnSurface)
                }
                if (TransporteApp.busesUTPActivos && empresa != TematicaEmpresa.UTP) {
                    Text(
                        L.t("Confirmar otra empresa vuelve al transporte urbano y termina el viaje en curso.",
                            "Confirming another company returns to city transport and ends the current trip."),
                        style = BodyXs, color = OnSurfaceVariant
                    )
                }
            }
        }
        if (sedes.size > 4) {
            Spacer(Modifier.height(12.dp))
            TextField(
                value = busquedaSede,
                onValueChange = { busquedaSede = it },
                placeholder = { Text(L.t("Buscar sede o dirección", "Search workplace or address"), style = BodyMd) },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp)) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = SurfaceContainerLow, unfocusedContainerColor = SurfaceContainerLow,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(12.dp), singleLine = true, modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(L.t("SEDES EN TRUJILLO", "WORKPLACES IN TRUJILLO"), style = LabelCapsMd, color = OnSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp).semantics { heading() })
        Spacer(Modifier.height(8.dp))
        Surface(shape = RoundedCornerShape(14.dp), color = SuperficieAgrupada) {
            Column(Modifier.fillMaxWidth()) {
                when {
                    sedes.isEmpty() -> Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            L.f("No hay sedes verificadas de {0} disponibles para elegir en Trujillo por ahora.",
                                "There are no verified {0} workplaces available to select in Trujillo at present.", empresa.nombre),
                            style = BodyMd, color = OnSurface
                        )
                        if (TematicaEmpresaStore.seleccion != empresa) {
                            TextButton(onClick = { TransporteApp.seleccionarEmpresa(empresa); onCerrar() }, modifier = Modifier.heightIn(min = 44.dp)) {
                                Text(L.t("Seleccionar empresa sin sede", "Select company without a workplace"))
                            }
                        }
                    }
                    sedesFiltradas.isEmpty() -> Text(L.t("No encontramos esa sede.", "No matching workplace."), style = BodySm,
                        color = OnSurfaceVariant, modifier = Modifier.padding(14.dp))
                    else -> sedesFiltradas.forEachIndexed { i, sede ->
                        if (i > 0) HorizontalDivider(color = OutlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(start = 52.dp))
                        val elegida = TematicaEmpresaStore.seleccion == empresa && TransporteApp.sedeSeleccionada?.id == sede.id
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .selectable(selected = elegida, role = Role.Button) {
                                        com.example.rutautpnative.ui.components.AppHaptics.seleccion()
                                        TransporteApp.usarSedeTrabajo(sede)
                                        onCerrar()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .semantics(mergeDescendants = true) {}
                            ) {
                                Icon(if (elegida) Icons.Filled.CheckCircle else Icons.Filled.Place, null, tint = AcentoInterfaz, modifier = Modifier.size(24.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(sede.nombre, style = BodyMdMedium, color = OnSurface)
                                    Text(sede.direccion, style = BodySm, color = OnSurfaceVariant)
                                }
                            }
                            IconButton(onClick = {
                                runCatching {
                                    contexto.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(sede.enlaceGoogleMaps)))
                                }
                            }) {
                                Icon(Icons.Filled.Map, L.t("Ver ", "View ") + sede.nombre + L.t(" en Google Maps", " in Google Maps"), tint = AcentoInterfaz)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (sedes.isEmpty()) L.t("Tu referencia actual del mapa se conserva hasta que elijas una sede disponible.",
                "Your current map reference is kept until you choose an available workplace.")
            else L.t("La sede será tu referencia en el mapa y la app usará los colores de tu empresa.",
                "Your workplace will be your map reference and the app will use your company colors."),
            style = BodyXs, color = OnSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}
