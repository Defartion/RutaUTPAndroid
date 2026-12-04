package com.example.rutautpnative.ui.components

import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.Icons
import com.example.rutautpnative.ui.idioma.L
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Icecream
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.LocalPizza
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.LunchDining
import androidx.compose.material.icons.filled.RamenDining
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SetMeal
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Water
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.rutautpnative.model.CategoriaLugar
import com.example.rutautpnative.model.CategoriaNegocio

//----Íconos de categoría (compartidos entre pantallas)----
// Antes estaban duplicados: GuardadoScreen + SeguridadScreen (lugares) y
// PerfilScreen + NavegacionScreen (negocios). Una sola fuente de verdad.

fun iconoParaCategoria(cat: CategoriaLugar): ImageVector = when (cat) {
    CategoriaLugar.UNIVERSIDAD -> Icons.Filled.School
    CategoriaLugar.HOGAR       -> Icons.Filled.Home
    CategoriaLugar.TIENDA      -> Icons.Filled.Storefront
    CategoriaLugar.RESTAURANTE -> Icons.Filled.Restaurant
    CategoriaLugar.PLAZA       -> Icons.Filled.AccountBalance
    CategoriaLugar.PLAYA       -> Icons.Filled.Water
    CategoriaLugar.TRABAJO -> Icons.Filled.Work
    CategoriaLugar.ESTUDIOS -> Icons.Filled.MenuBook
    CategoriaLugar.SALUD -> Icons.Filled.MedicalServices
    CategoriaLugar.MERCADO -> Icons.Filled.ShoppingBasket
    CategoriaLugar.CENTRO_COMERCIAL -> Icons.Filled.ShoppingBag
    CategoriaLugar.CAFETERIA -> Icons.Filled.LocalCafe
    CategoriaLugar.PARQUE -> Icons.Filled.Park
    CategoriaLugar.GIMNASIO -> Icons.Filled.FitnessCenter
    CategoriaLugar.PARADERO -> Icons.Filled.DirectionsBus
    CategoriaLugar.PERSONALIZADO -> Icons.Filled.Star
    CategoriaLugar.OTRO        -> Icons.Filled.LocationOn
}

fun iconoParaCategoria(cat: CategoriaNegocio): ImageVector = when (cat) {
    CategoriaNegocio.POLLERIA    -> Icons.Filled.DinnerDining
    CategoriaNegocio.MENU        -> Icons.Filled.Restaurant
    CategoriaNegocio.CAFETERIA   -> Icons.Filled.LocalCafe
    CategoriaNegocio.CHIFA       -> Icons.Filled.RamenDining
    CategoriaNegocio.SALCHIPAPAS -> Icons.Filled.Fastfood
    CategoriaNegocio.PANADERIA   -> Icons.Filled.BakeryDining
    CategoriaNegocio.HELADERIA   -> Icons.Filled.Icecream
    CategoriaNegocio.JUGUERIA    -> Icons.Filled.LocalDrink
    CategoriaNegocio.PIZZA       -> Icons.Filled.LocalPizza
    CategoriaNegocio.BURGER      -> Icons.Filled.LunchDining
    CategoriaNegocio.CEVICHERIA  -> Icons.Filled.SetMeal
    CategoriaNegocio.EMPANADAS   -> Icons.Filled.BakeryDining
}

/** Iconos personalizados de lugar, en el orden de IconoLugar.opciones de iOS. Los ids son estables (se guardan). */
val iconosPersonalizadosLugar: List<Pair<String, ImageVector>> = listOf(
    "favorite" to Icons.Filled.Favorite, "star" to Icons.Filled.Star, "flag" to Icons.Filled.Flag,
    "people" to Icons.Filled.People, "apartment" to Icons.Filled.Apartment, "local_library" to Icons.Filled.LocalLibrary,
    "local_pharmacy" to Icons.Filled.LocalPharmacy, "hotel" to Icons.Filled.Hotel, "shopping_cart" to Icons.Filled.ShoppingCart,
    "directions_car" to Icons.Filled.DirectionsCar, "flight" to Icons.Filled.Flight, "train" to Icons.Filled.Train,
    "pedal_bike" to Icons.Filled.PedalBike, "directions_run" to Icons.Filled.DirectionsRun, "sports_soccer" to Icons.Filled.SportsSoccer,
    "pets" to Icons.Filled.Pets, "eco" to Icons.Filled.Eco, "landscape" to Icons.Filled.Landscape, "wb_sunny" to Icons.Filled.WbSunny,
    "nights_stay" to Icons.Filled.NightsStay, "music_note" to Icons.Filled.MusicNote, "movie" to Icons.Filled.Movie,
    "sports_esports" to Icons.Filled.SportsEsports, "card_giftcard" to Icons.Filled.CardGiftcard, "photo_camera" to Icons.Filled.PhotoCamera,
    "content_cut" to Icons.Filled.ContentCut, "build" to Icons.Filled.Build, "payments" to Icons.Filled.Payments)

/** Nombre accesible de cada icono personalizado (como en iOS). */
fun nombreIconoLugar(id: String): String = when (id) {
    "favorite" -> L.t("Corazón", "Heart"); "star" -> L.t("Estrella", "Star"); "flag" -> L.t("Bandera", "Flag")
    "people" -> L.t("Personas", "People"); "apartment" -> L.t("Edificio", "Building"); "local_library" -> L.t("Biblioteca", "Library")
    "local_pharmacy" -> L.t("Farmacia", "Pharmacy"); "hotel" -> L.t("Hotel", "Hotel"); "shopping_cart" -> L.t("Compras", "Shopping")
    "directions_car" -> L.t("Auto", "Car"); "flight" -> L.t("Avión", "Airplane"); "train" -> L.t("Tren", "Train")
    "pedal_bike" -> L.t("Bicicleta", "Bicycle"); "directions_run" -> L.t("Correr", "Running"); "sports_soccer" -> L.t("Fútbol", "Soccer")
    "pets" -> L.t("Mascota", "Pet"); "eco" -> L.t("Naturaleza", "Nature"); "landscape" -> L.t("Montaña", "Mountain")
    "wb_sunny" -> L.t("Sol", "Sun"); "nights_stay" -> L.t("Noche", "Night"); "music_note" -> L.t("Música", "Music")
    "movie" -> L.t("Cine", "Cinema"); "sports_esports" -> L.t("Juegos", "Games"); "card_giftcard" -> L.t("Regalo", "Gift")
    "photo_camera" -> L.t("Cámara", "Camera"); "content_cut" -> L.t("Peluquería", "Hair salon"); "build" -> L.t("Taller", "Workshop")
    "payments" -> L.t("Dinero", "Money")
    else -> CategoriaLugar.entries.firstOrNull { it.icono == id }?.etiqueta ?: id
}

/** Icono por id guardado: los personalizados y los de categoría (iOS ofrece ambos). */
fun iconoLugarPorId(id: String?): ImageVector? = id?.let { valor ->
    iconosPersonalizadosLugar.firstOrNull { it.first == valor }?.second
        ?: CategoriaLugar.entries.firstOrNull { it.icono == valor }?.let { iconoParaCategoria(it) }
}

fun iconoParaLugar(lugar: com.example.rutautpnative.model.LugarGuardado): ImageVector =
    iconoLugarPorId(lugar.iconoPersonalizado) ?: iconoParaCategoria(if (lugar.esParadero) CategoriaLugar.PARADERO else lugar.categoria)
