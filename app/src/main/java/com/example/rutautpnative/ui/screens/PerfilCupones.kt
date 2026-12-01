package com.example.rutautpnative.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rutautpnative.data.gtfs.TransporteApp
import com.example.rutautpnative.data.imagenes.CarnetImageStore
import com.example.rutautpnative.data.imagenes.ProfileImageStore
import com.example.rutautpnative.data.negocios.CuponesStore
import com.example.rutautpnative.data.negocios.NegociosService
import com.example.rutautpnative.data.PreferenciasPerfilStore
import com.example.rutautpnative.data.CarnetPerfil
import com.example.rutautpnative.data.PreferenciasVisualesPerfilStore
import com.example.rutautpnative.data.senias.SeniasPrefs
import com.example.rutautpnative.model.CategoriaNegocio
import com.example.rutautpnative.model.Negocio
import com.example.rutautpnative.navigation.AppRouter
import com.example.rutautpnative.navigation.AppScreen
import com.example.rutautpnative.ui.components.BottomNavBar
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.components.cuponVigente
import com.example.rutautpnative.ui.components.formatoVenceCupon
import com.example.rutautpnative.ui.components.iconoParaCategoria
import com.example.rutautpnative.ui.theme.*
import com.example.rutautpnative.ui.theme.TematicaEmpresa
import com.example.rutautpnative.ui.theme.TematicaEmpresaStore
import kotlinx.coroutines.launch

@Composable
private fun PerfilCuponCard(negocio: Negocio, onQuitar: () -> Unit, onVerPromocion: () -> Unit) {
    val cupon = negocio.cupon ?: return
    val vigente = cuponVigente(cupon.vence)
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var copiado by remember { mutableStateOf(false) }

    // La confirmación "Código copiado" dura 2.5 s y luego se revierte sola.
    LaunchedEffect(copiado) {
        if (copiado) { kotlinx.coroutines.delay(2500); copiado = false }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceContainerLowest),
        modifier = Modifier.width(285.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            //----Encabezado: ícono de categoría + nombre + categoría + chevron----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(negocio.categoria.color.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(iconoParaCategoria(negocio.categoria), null, tint = negocio.categoria.color, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(negocio.nombre, style = BodyMdMedium, color = OnSurface, maxLines = 1)
                    Text(negocio.categoria.etiqueta, style = BodySm, color = OnSurfaceVariant)
                }
                Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(10.dp))

            //----Detalle del cupón----
            Text(cupon.detalle.texto(), style = BodySm, color = OnSurface)
            Spacer(Modifier.height(8.dp))

            //----Estado + tipo demo----
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                        .background(if (vigente) SecondaryContainer else ErrorContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                        Text(
                            if (vigente) L.t("Guardado", "Saved") else L.t("Vencido", "Expired"),
                            style = LabelCapsSm,
                        color = if (vigente) OnSecondaryContainer else OnErrorContainer
                    )
                }
                Text(L.t("Cupón demo", "Demo coupon"), style = LabelCapsSm, color = OnSurfaceVariant)
            }
            if (!cupon.vence.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(L.t("Vence: ", "Expires: ") + formatoVenceCupon(cupon.vence), style = BodySm, color = OnSurfaceVariant)
            }

            Spacer(Modifier.height(10.dp))
            Divider()
            Spacer(Modifier.height(10.dp))

            //----Código + copiar----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    cupon.codigo,
                    style = BodyMdMedium.copy(fontFamily = FontFamily.Monospace, letterSpacing = 2.sp),
                    color = if (vigente) OnSurface else OnSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(cupon.codigo))
                        copiado = true
                    },
                    enabled = vigente
                ) {
                    Icon(
                        if (copiado) Icons.Filled.Check else Icons.Filled.ContentCopy,
                        "Copiar código",
                        tint = when {
                            copiado -> Tertiary
                            vigente -> AppPrimary
                            else -> OnSurfaceVariant.copy(alpha = 0.4f)
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (copiado) {
                Text(L.t("Código copiado", "Code copied"), style = BodyXs, color = Tertiary)
            }
            Spacer(Modifier.height(4.dp))

            //----Fila inferior: ver promoción + quitar----
            Row(verticalAlignment = Alignment.CenterVertically) {
                // "Ver promoción": abre el detalle del negocio (NegocioDetailCard
                // de NegociosDemoComponents) en un sheet.
                Text(
                    L.t("Ver promoción", "View promotion"),
                    style = BodySm, color = AppPrimary,
                    modifier = Modifier.clickable { onVerPromocion() }
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onQuitar) {
                    Icon(Icons.Filled.BookmarkRemove, "Quitar cupón", tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

//----Sección "Mis cupones" (PerfilCuponesGuardados.swift de iOS fc8563a)----
// Una fila en Perfil abre la colección en una hoja; cada cupón abre su ficha
// con el ticket. Los cupones guardados persisten (DataStore); aquí solo se consumen.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MisCuponesSection(
    cupones: List<Negocio>,
    onExplorar: () -> Unit,
    onQuitar: (Negocio) -> Unit,
    onVerPromocion: (Negocio) -> Unit,
    modifier: Modifier = Modifier
) {
    var coleccion by remember { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(18.dp), color = SuperficieAgrupada, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.clickable { coleccion = true }.heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Filled.ConfirmationNumber, null, tint = AcentoInterfaz, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(L.t("Mis cupones", "My coupons"), style = BodyMdMedium, color = OnSurface)
                Text(
                    if (cupones.isEmpty()) L.t("Sin cupones guardados", "No saved coupons") else L.t("Promociones demo", "Demo offers"),
                    style = BodyXs, color = OnSurfaceVariant
                )
            }
            if (cupones.isNotEmpty()) Text("${cupones.size}", style = BodySm, color = OnSurfaceVariant)
            Icon(Icons.Filled.ChevronRight, null, tint = OnSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
        }
    }
    if (coleccion) ModalBottomSheet(
        onDismissRequest = { coleccion = false }, containerColor = AppBackground,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.94f)) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(L.t("Mis cupones", "My coupons"), style = HeadlineSm, color = OnSurface, modifier = Modifier.weight(1f))
                TextButton(onClick = { coleccion = false }) { Text(L.t("Listo", "Done")) }
            }
            if (cupones.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                ) {
                    Icon(Icons.Filled.ConfirmationNumber, null, tint = OnSurfaceVariant, modifier = Modifier.size(44.dp))
                    Text(L.t("Sin cupones guardados", "No saved coupons"), style = HeadlineSm, color = OnSurface)
                    Text(L.t("Guarda un cupón desde un negocio del mapa.", "Save a coupon from a business on the map."),
                        style = BodySm, color = OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    TextButton(onClick = { coleccion = false; onExplorar() }, modifier = Modifier.heightIn(min = 44.dp)) {
                        Text(L.t("Explorar negocios", "Explore businesses"))
                    }
                }
            } else {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Text(L.t("Promociones demo", "Demo offers").uppercase(), style = LabelCapsSm, color = OnSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, bottom = 6.dp))
                    Surface(shape = RoundedCornerShape(14.dp), color = SuperficieAgrupada) {
                        Column {
                            cupones.forEachIndexed { i, negocio ->
                                if (i > 0) HorizontalDivider(color = OutlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(start = 64.dp))
                                FilaCuponGuardado(negocio, onAbrir = { onVerPromocion(negocio) }, onQuitar = { onQuitar(negocio) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaCuponGuardado(negocio: Negocio, onAbrir: () -> Unit, onQuitar: () -> Unit) {
    val cupon = negocio.cupon ?: return
    val vigente = cuponVigente(cupon.vence)
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onAbrir).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(negocio.categoria.color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Icon(iconoParaCategoria(negocio.categoria), null, tint = negocio.categoria.color, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(cupon.detalle.texto(), style = BodySmMedium, color = OnSurface, maxLines = 2)
            Text(if (vigente) negocio.nombre else L.t("Vencido", "Expired") + " · " + negocio.nombre, style = BodyXs, color = OnSurfaceVariant, maxLines = 1)
        }
        // Equivale al deslizar para quitar de iOS.
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, L.t("Más opciones de ", "More options for ") + negocio.nombre, tint = OnSurfaceVariant)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(L.t("Quitar", "Remove"), color = AppError) }, onClick = { menu = false; onQuitar() })
            }
        }
    }
}

