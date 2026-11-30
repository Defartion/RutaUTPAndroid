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
import androidx.compose.ui.semantics.heading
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
private fun LogoEmpresa(empresa: TematicaEmpresa, modifier: Modifier = Modifier) {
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

/// Fila compacta "MI SEDE DE TRABAJO" para Ajustes (SelectorSedeTrabajo iOS):
/// muestra la sede vigente y abre la hoja de empresas y sedes.
@Composable
fun SelectorSedeTrabajo(onAbrir: () -> Unit, modifier: Modifier = Modifier) {
    val sede = TransporteApp.sedeSeleccionada
    Column(modifier = modifier) {
        Text(L.t("MI SEDE DE TRABAJO", "MY WORKPLACE"), style = LabelCapsMd, color = OnSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Text(
            L.t(
                "Elige la sede que aparecerá como referencia al abrir el mapa.",
                "Choose the workplace shown as a reference when you open the map."
            ),
            style = BodyXs, color = OnSurfaceVariant
        )
        if (sede?.tematica == TematicaEmpresa.UTP) {
            Spacer(Modifier.height(4.dp))
            Text(
                L.t(
                    "UTP es la opción predeterminada. Puedes elegir otra empresa y sede cuando quieras.",
                    "UTP is the default option. You can choose another company and workplace at any time."
                ),
                style = BodyXs, color = OnSurfaceVariant
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceContainerLow)
                .clickable { onAbrir() }
                .padding(16.dp)
        ) {
            if (sede != null) LogoEmpresa(sede.tematica, Modifier.size(36.dp)) else Icon(Icons.Filled.Business, null, tint = AppPrimary, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    sede?.nombre ?: L.t("Elegir empresa y sede", "Choose company and workplace"),
                    style = BodyMdMedium, color = OnSurface
                )
                sede?.let {
                    Text(it.direccion, style = BodyXs, color = OnSurfaceVariant)
                }
            }
            Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

/// Una sola hoja: elegir una marca abre sus sedes sin cambiar aún el contexto
/// (SelectorTematicasSheet + SedeTrabajoSheet del iOS). UTP aplica directo.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectorTematicasSheet(onCerrar: () -> Unit) {
    var busqueda by remember { mutableStateOf("") }
    var empresaParaSede by remember { mutableStateOf<TematicaEmpresa?>(null) }

    ModalBottomSheet(onDismissRequest = onCerrar, containerColor = AppBackground) {
        if (empresaParaSede != null) {
            ContenidoSedeTrabajo(
                empresaInicial = empresaParaSede!!,
                onVolverATematicas = { empresaParaSede = null },
                onCerrar = onCerrar
            )
        } else {
            ContenidoTematicas(
                busqueda = busqueda,
                onBusqueda = { busqueda = it },
                onElegir = { opcion ->
                    if (opcion == TematicaEmpresa.UTP) {
                        TransporteApp.usarSedeTrabajo(CatalogoSedesTrabajo.campusUTP)
                        onCerrar()
                    } else {
                        empresaParaSede = opcion
                    }
                },
                onCerrar = onCerrar
            )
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

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                L.t("Temáticas de colores", "Color themes"),
                style = HeadlineSm, color = OnSurface,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            if (textoGrande) {
                IconButton(onClick = onCerrar) {
                    Icon(Icons.Filled.Close, L.t("Cerrar", "Close"), tint = OnSurface)
                }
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        )
        LazyVerticalGrid(
            columns = if (textoGrande) GridCells.Fixed(1) else GridCells.Adaptive(145.dp),
            contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    L.t(
                        "Elige la empresa a la que perteneces. Después podrás confirmar tu sede.",
                        "Choose the company you belong to. Then you can confirm your workplace."
                    ),
                    style = BodyMd, color = OnSurfaceVariant
                )
            }
            if (TransporteApp.busesUTPActivos) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        L.t(
                            "Confirmar otra empresa vuelve al transporte urbano y termina el viaje en curso.",
                            "Confirming another company returns to city transport and ends the current trip."
                        ),
                        style = BodyXs, color = OnSurfaceVariant
                    )
                }
            }
            if (opciones.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        L.t("No encontramos esa empresa.", "No matching company."),
                        style = BodySm, color = OnSurfaceVariant
                    )
                }
            } else {
                items(opciones, key = { it.id }) { opcion ->
                    TarjetaTematica(
                        empresa = opcion,
                        elegida = elegida == opcion,
                        onClick = { onElegir(opcion) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TarjetaTematica(
    empresa: TematicaEmpresa,
    elegida: Boolean,
    onClick: () -> Unit
) {
    val forma = RoundedCornerShape(14.dp)
    val alturaLogo = with(LocalDensity.current) { 34.sp.toDp() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        modifier = Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(SurfaceContainerLowest)
            .border(
                if (elegida) 2.dp else 1.dp,
                if (elegida) OnSurface else OutlineVariant,
                forma
            )
            .selectable(selected = elegida, role = Role.Button) {
                com.example.rutautpnative.ui.components.AppHaptics.seleccion()
                onClick()
            }
            .padding(16.dp)
            .heightIn(min = 100.dp)
    ) {
        LogoEmpresa(empresa, Modifier.fillMaxWidth().height(alturaLogo))
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .padding(top = 5.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(PaletasEmpresa.paleta(empresa).colorMarca)
            )
            Text(
                empresa.nombre,
                style = BodySm.copy(fontWeight = FontWeight.SemiBold),
                color = OnSurface,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(
                if (elegida) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                null,
                tint = OnSurface,
                modifier = Modifier.size(16.dp)
            )
        }
        if (empresa == TematicaEmpresa.UTP) {
            Text(L.t("Predeterminada", "Default"), style = BodyXs, color = OnSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

/// Contenido de "Mi sede de trabajo" (SedeTrabajoSheet iOS): cambiar empresa,
/// sedes verificadas de Trujillo, colores sin sede (Popeyes) y volver a UTP.
@Composable
fun ContenidoSedeTrabajo(
    empresaInicial: TematicaEmpresa?,
    onVolverATematicas: (() -> Unit)?,
    onCerrar: () -> Unit
) {
    var empresa by remember { mutableStateOf(empresaInicial ?: TransporteApp.sedeSeleccionada?.tematica ?: TematicaEmpresa.UTP) }
    var mostrarEmpresas by remember { mutableStateOf(false) }
    var busquedaSede by remember { mutableStateOf("") }

    val sedes = CatalogoSedesTrabajo.sedes(empresa)
    val consulta = busquedaSede.trim()
    val sedesFiltradas = sedes.filter {
        consulta.isEmpty() || it.nombre.contains(consulta, ignoreCase = true) ||
            it.direccion.contains(consulta, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onVolverATematicas != null) {
                TextButton(onClick = onVolverATematicas) { Text(L.t("Temáticas", "Themes")) }
            }
            Text(
                L.t("Mi sede de trabajo", "My workplace"),
                style = HeadlineSm, color = OnSurface, modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onCerrar) { Text(L.t("Cerrar", "Close")) }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            L.t(
                "Elige la sede a la que perteneces. El mapa y los colores usarán esa empresa al confirmar.",
                "Choose the workplace you belong to. The map and colors will use that company when you confirm."
            ),
            style = BodySm, color = OnSurfaceVariant
        )
        if (TransporteApp.busesUTPActivos && empresa != TematicaEmpresa.UTP) {
            Spacer(Modifier.height(6.dp))
            Text(
                L.t(
                    "Al elegir una sede volverás al transporte urbano y terminará el viaje en curso.",
                    "Choosing a workplace returns to city transport and ends the current trip."
                ),
                style = BodyXs, color = OnSurfaceVariant
            )
        }
        Spacer(Modifier.height(14.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceContainerLow)
                .clickable { mostrarEmpresas = !mostrarEmpresas }
                .padding(14.dp)
        ) {
            LogoEmpresa(empresa, Modifier.size(width = 80.dp, height = 28.dp))
            Text(L.t("Cambiar empresa", "Change company"), style = BodyMdMedium, color = OnSurface, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
        }

        if (mostrarEmpresas) {
            Spacer(Modifier.height(8.dp))
            TematicaEmpresa.todas.forEach { marca ->
                val nota = when {
                    marca == TematicaEmpresa.UTP -> L.t("Predeterminado", "Default")
                    marca == TematicaEmpresa.POPEYES -> L.t("Próximamente", "Coming soon")
                    CatalogoSedesTrabajo.sedes(marca).isEmpty() -> L.t("Sin sedes verificadas", "No verified workplaces")
                    else -> null
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (empresa == marca) PrimaryFixed else SurfaceContainerLow)
                        .clickable {
                            empresa = marca
                            busquedaSede = ""
                            mostrarEmpresas = false
                        }
                        .padding(14.dp)
                ) {
                    LogoEmpresa(marca, Modifier.size(width = 80.dp, height = 24.dp))
                    Text(marca.nombre, style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                    nota?.let { Text(it, style = BodyXs, color = OnSurfaceVariant) }
                    Icon(
                        if (empresa == marca) Icons.Filled.CheckCircle else Icons.Filled.Business,
                        null,
                        tint = if (empresa == marca) AppPrimary else Outline,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(L.t("SEDES EN TRUJILLO", "WORKPLACES IN TRUJILLO"), style = LabelCapsMd, color = OnSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        if (sedes.isEmpty()) {
            Text(
                if (empresa == TematicaEmpresa.POPEYES)
                    L.t(
                        "Próximamente. Aún no hay sedes de Popeyes disponibles para elegir en Trujillo.",
                        "Coming soon. There are no Popeyes workplaces available to select in Trujillo yet."
                    )
                else
                    L.f("No hay sedes verificadas de {0} disponibles para elegir en Trujillo por ahora.", "There are no verified {0} workplaces available to select in Trujillo at present.", (empresa.nombre).toString()
                    ),
                style = BodySm, color = OnSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                L.t(
                    "Tu referencia actual del mapa se conserva hasta que elijas una sede disponible.",
                    "Your current map reference is kept until you choose an available workplace."
                ),
                style = BodyXs, color = OnSurfaceVariant
            )
            if (TematicaEmpresaStore.seleccion != empresa) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        TransporteApp.seleccionarEmpresa(empresa)
                        onCerrar()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        L.f("Aplicar colores de {0}", "Apply {0} colors", (empresa.nombre).toString()),
                        style = BodyMdMedium, color = AppPrimary
                    )
                }
            }
        } else if (sedesFiltradas.isEmpty()) {
            Text(L.t("No encontramos esa sede.", "No matching workplace."), style = BodySm, color = OnSurfaceVariant)
        } else {
            sedesFiltradas.forEach { sede ->
                val seleccionada = TransporteApp.sedeSeleccionada?.id == sede.id
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppSurface)
                        .clickable {
                            com.example.rutautpnative.ui.components.AppHaptics.seleccion()
                            TransporteApp.usarSedeTrabajo(sede)
                            onCerrar()
                        }
                        .padding(14.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(sede.nombre, style = BodyMdMedium, color = OnSurface)
                        Text(sede.direccion, style = BodyXs, color = OnSurfaceVariant)
                    }
                    Icon(
                        if (seleccionada) Icons.Filled.CheckCircle else Icons.Filled.Place,
                        null,
                        tint = AppPrimary, modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        if (TransporteApp.sedeSeleccionada?.tematica != TematicaEmpresa.UTP) {
            Spacer(Modifier.height(10.dp))
            TextButton(
                onClick = {
                    TransporteApp.usarSedeTrabajo(CatalogoSedesTrabajo.campusUTP)
                    onCerrar()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(L.t("Usar UTP como sede predeterminada", "Use UTP as the default workplace"), style = BodyMdMedium, color = AppPrimary)
            }
        }
    }
}
