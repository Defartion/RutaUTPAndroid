package com.example.rutautpnative.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.*

//----Formulario de referencia de tarjeta (puerto del TarjetaFormSheet.swift)----
// Diseno HONESTO del iOS: SOLO el nombre, la red y los ULTIMOS 4 DIGITOS.
// Nunca el numero completo ni el CVV: la referencia no permite pagar, ni
// recargar el monedero, ni usar NFC (texto del footer).

//----Añadir referencia (TarjetaFormSheet de iOS)----
// Nombre, red y últimos 4 dígitos en un formulario agrupado, con «Cancelar»
// arriba y «Guardar referencia» al final.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TarjetaFormSheet(
    onGuardar: (nombre: String, red: String, ultimos4: String) -> Boolean,
    onCancelar: () -> Unit
) {
    val redes = listOf("Visa", "Mastercard", "American Express", "Diners Club", L.t("Otra", "Other"))
    var nombre by remember { mutableStateOf("") }
    var red by remember { mutableStateOf("Visa") }
    var ultimos4 by remember { mutableStateOf("") }
    var menuRed by remember { mutableStateOf(false) }
    val valido = nombre.isNotBlank() && ultimos4.length == 4
    val colores = TextFieldDefaults.colors(focusedContainerColor = SuperficieAgrupada, unfocusedContainerColor = SuperficieAgrupada,
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent)

    ModalBottomSheet(onDismissRequest = onCancelar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = AppBackground) {
        Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            Text(L.t("Añadir referencia", "Add reference"), style = HeadlineXs, color = OnSurface,
                modifier = Modifier.semantics { heading() }.then(com.example.rutautpnative.ui.components.recordarFocoDeTitulo("tarjeta")))
            TextButton(onClick = onCancelar, modifier = Modifier.align(Alignment.CenterStart)) {
                Text(L.t("Cancelar", "Cancel"), style = BodyMdMedium, color = AcentoInterfaz)
            }
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding()
            .padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            com.example.rutautpnative.ui.components.SeccionMenu(pie = L.t("Se guardarán el nombre, la red y los últimos cuatro dígitos en este dispositivo. No introduzcas el número completo ni el CVV. No vincula la tarjeta con el banco ni habilita pagos.",
                "The name, network and last four digits will be saved on this device. Don't enter the full card number or CVV. This does not link the card to the bank or enable payments.")) {
                TextField(nombre, { nombre = it.take(60) }, singleLine = true, colors = colores,
                    placeholder = { Text(L.t("Nombre (ej. Débito personal)", "Name (e.g. Personal debit)")) },
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = L.t("Nombre (ej. Débito personal)", "Name (e.g. Personal debit)") })
                com.example.rutautpnative.ui.components.DivisorSeccion()
                Box {
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.DropdownList) { menuRed = true }
                        .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(L.t("Red de la tarjeta", "Card network"), style = BodyMd, color = OnSurface, modifier = Modifier.weight(1f))
                        Text(red, style = BodyMd, color = OnSurfaceVariant)
                        Icon(Icons.Filled.UnfoldMore, null, tint = OnSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = menuRed, onDismissRequest = { menuRed = false }) {
                        redes.forEach { r -> DropdownMenuItem(text = { Text(r) }, onClick = { red = r; menuRed = false },
                            trailingIcon = { if (r == red) Icon(Icons.Filled.Check, null, tint = AcentoInterfaz) }) }
                    }
                }
                com.example.rutautpnative.ui.components.DivisorSeccion()
                TextField(ultimos4, { entrada -> ultimos4 = entrada.filter { it in '0'..'9' }.take(4) }, singleLine = true, colors = colores,
                    placeholder = { Text(L.t("Últimos 4 dígitos", "Last 4 digits")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = L.t("Últimos 4 dígitos", "Last 4 digits") })
            }
            com.example.rutautpnative.ui.components.SeccionMenu {
                TextButton(onClick = { onGuardar(nombre.trim(), red, ultimos4) }, enabled = valido, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(L.t("Guardar referencia", "Save reference"), color = if (valido) AcentoInterfaz else OnSurfaceVariant, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
