package com.example.rutautpnative.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.model.Negocio
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.components.cuponVigente
import com.example.rutautpnative.ui.components.iconoParaCategoria
import com.example.rutautpnative.ui.theme.*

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

