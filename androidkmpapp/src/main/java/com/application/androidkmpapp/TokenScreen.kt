package com.application.androidkmpapp

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.crossplatform.sdk.presentation.theme.BoxPayThemeMode

data class BoxPayConfig(
    val token: String,
    val shopperToken: String?,
    val isTestEnv: Boolean,
    val isSuccessScreenVisible: Boolean,
    val isFailedScreenVisible: Boolean,
    val showQROnLoad: Boolean,
    val ctaBorderRadius: Int,
    val isSICheckBoxChecked: Boolean,
    val isSICheckBoxEnabled: Boolean,
    val focusedTextInputBorderColor: String,
    val unfocusedTextInputBorderColor: String,
    val paymentMethodList : List<String>,
    val isBoxPayPayButtonVisible : Boolean,
    val fontFamily : String,
    /** Theme the merchant wants the SDK to use. */
    val themeMode: BoxPayThemeMode = BoxPayThemeMode.SYSTEM,
)

@SuppressLint("MutableCollectionMutableState")
@Composable
fun TokenScreen(onProceed: (BoxPayConfig) -> Unit) {

    val token                       = remember { mutableStateOf("") }
    val shopperToken                = remember { mutableStateOf("") }
    val isTestEnv                   = remember { mutableStateOf(true) }
    val isSuccessScreenVisible      = remember { mutableStateOf(false) }
    val isFailedScreenVisible       = remember { mutableStateOf(false) }
    val showQROnLoad                = remember { mutableStateOf(false) }
    val ctaBorderRadius             = remember { mutableIntStateOf(12) }
    val isSICheckBoxChecked         = remember { mutableStateOf(false) }
    val isSICheckBoxEnabled         = remember { mutableStateOf(false) }
    val isBoxPayPayButtonVisible = remember { mutableStateOf(false) }
    val focusedTextInputBorderColor = remember { mutableStateOf("#2D2B32") }
    val unfocusedTextInputBorderColor = remember { mutableStateOf("#ADACB0") }
    val focusedDropdownExpanded   = remember { mutableStateOf(false) }
    val unfocusedDropdownExpanded = remember { mutableStateOf(false) }
    val selectedThemeMode           = remember { mutableStateOf(BoxPayThemeMode.SYSTEM) }

    val paymentMethods = remember {
        mutableStateOf(
            mutableSetOf<String>()
        )
    }

    val paymentMethodDropdownExpanded = remember {
        mutableStateOf(false)
    }

    val availablePaymentMethods = listOf(
        "UPI",
        "CARDS",
        "WALLET",
        "NETBANKING",
        "BUYNOWPAYLATER",
        "EMI",
        "GOOGLEPAY",
        "APPLEPAY",
        "REVOLUTPAY",
        "AFFIRM",
        "PAYNOW",
        "PIX"
    )

    val presetColors = listOf(
        "None"    to "",
        "Charcoal"  to "#2D2B32",
        "Grey"      to "#ADACB0",
        "Black"     to "#000000",
        "Blue"      to "#1A73E8",
        "Green"     to "#1CA672",
        "Red"       to "#E53935",
        "Purple"    to "#7B1FA2",
    )
    val fontFamily = remember { mutableStateOf("None") }
    val fontDropdownExpanded = remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // ── Token ──────────────────────────────────────────────
        TokenField(label = "Token *", value = token.value) { token.value = it }

        // ── Shopper Token ──────────────────────────────────────
        TokenField(label = "Shopper Token (optional)", value = shopperToken.value) { shopperToken.value = it }

        // ── Color fields ───────────────────────────────────────
        ColorPickerField(
            label                = "Focused Border Color",
            selectedColor        = focusedTextInputBorderColor.value,
            onColorChange        = { focusedTextInputBorderColor.value = it },
            presetColors         = presetColors,
            dropdownExpanded     = focusedDropdownExpanded.value,
            onDropdownExpandChange = { focusedDropdownExpanded.value = it }
        )

        // ── Unfocused Border Color ─────────────────────────────────
        ColorPickerField(
            label                = "Unfocused Border Color",
            selectedColor        = unfocusedTextInputBorderColor.value,
            onColorChange        = { unfocusedTextInputBorderColor.value = it },
            presetColors         = presetColors,
            dropdownExpanded     = unfocusedDropdownExpanded.value,
            onDropdownExpandChange = { unfocusedDropdownExpanded.value = it }
        )

        // ── CTA Border Radius slider ───────────────────────────
        OutlinedTextField(
            value = ctaBorderRadius.intValue.toString(),
            onValueChange = { ctaBorderRadius.intValue = it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 },
            label = {
                Text(text = "CTA Border Radius",  fontWeight = FontWeight.Normal, fontSize = 16.sp)
            },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().height(62.dp),
            textStyle = TextStyle(
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                color = Color(0xFF0A090B)
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            maxLines = 1
        )

        MultiSelectPaymentMethodDropdown(
            selectedMethods = paymentMethods.value,
            availableMethods = availablePaymentMethods,
            expanded = paymentMethodDropdownExpanded.value,
            onExpandedChange = {
                paymentMethodDropdownExpanded.value = it
            },
            onSelectionChanged = {
                paymentMethods.value = it.toMutableSet()
            }
        )
        FontFamilyDropdown(
            selected = fontFamily.value,
            expanded = fontDropdownExpanded.value,
            onExpandedChange = { fontDropdownExpanded.value = it },
            onSelect = { fontFamily.value = it }
        )

        // ── Theme Mode selector ────────────────────────────────
        ThemeModeSelector(
            selected = selectedThemeMode.value,
            onSelect = { selectedThemeMode.value = it }
        )

        // ── Toggle switches ────────────────────────────────────
        ToggleRow(label = "Test Environment",        checked = isTestEnv.value)              { isTestEnv.value = it }
        ToggleRow(label = "BoxPay Pay Button Visible (Only eligible in Elements)", checked = isBoxPayPayButtonVisible.value)    { isBoxPayPayButtonVisible.value = it }
        ToggleRow(label = "Show Success Screen",     checked = isSuccessScreenVisible.value) { isSuccessScreenVisible.value = it }
        ToggleRow(label = "Show Failed Screen",      checked = isFailedScreenVisible.value)  { isFailedScreenVisible.value = it }
        ToggleRow(label = "Show QR On Load",         checked = showQROnLoad.value)           { showQROnLoad.value = it }
        ToggleRow(label = "SI CheckBox Enabled",     checked = isSICheckBoxEnabled.value)    { isSICheckBoxEnabled.value = it }
        ToggleRow(label = "SI CheckBox Pre-Checked", checked = isSICheckBoxChecked.value)    { isSICheckBoxChecked.value = it }

        // ── Proceed button ─────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 24.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (token.value.isNotEmpty()) Color(0xFF1CA672) else Color(0xFFE6E6E6))
                .clickable(enabled = token.value.isNotEmpty()) {
                    onProceed(
                        BoxPayConfig(
                            token                       = token.value,
                            shopperToken                = shopperToken.value.ifBlank { null },
                            isTestEnv                   = isTestEnv.value,
                            isSuccessScreenVisible      = isSuccessScreenVisible.value,
                            isFailedScreenVisible       = isFailedScreenVisible.value,
                            showQROnLoad                = showQROnLoad.value,
                            ctaBorderRadius             = ctaBorderRadius.intValue,
                            isSICheckBoxChecked         = isSICheckBoxChecked.value,
                            isSICheckBoxEnabled         = isSICheckBoxEnabled.value,
                            focusedTextInputBorderColor   = focusedTextInputBorderColor.value,
                            unfocusedTextInputBorderColor = unfocusedTextInputBorderColor.value,
                            paymentMethodList = paymentMethods.value.toList(),
                            isBoxPayPayButtonVisible = isBoxPayPayButtonVisible.value,
                            fontFamily = if (fontFamily.value == "Default") "" else fontFamily.value,
                            themeMode = selectedThemeMode.value,
                        )
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text       = "Proceed",
                fontSize   = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color      = if (token.value.isNotEmpty()) Color.White else Color(0xFFADACAD),
                modifier   = Modifier.padding(vertical = 14.dp)
            )
        }
    }
}

// ── Reusable helpers ───────────────────────────────────────────────────────────

@Composable
private fun TokenField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value         = value,
        onValueChange = onChange,
        label = {
            Text(text = label, fontWeight = FontWeight.Normal, fontSize = 16.sp)
        },
        shape     = RoundedCornerShape(8.dp),
        modifier  = Modifier.fillMaxWidth().height(62.dp),
        textStyle = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize   = 16.sp,
            color      = Color(0xFF0A090B)
        ),
        maxLines = 1
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Three-segment button that lets testers pick the theme mode for the SDK
 * without touching system settings.
 */
@Composable
private fun ThemeModeSelector(
    selected: BoxPayThemeMode,
    onSelect: (BoxPayThemeMode) -> Unit,
) {
    val options = listOf(
        BoxPayThemeMode.DEFAULT  to "☀ Light",
        BoxPayThemeMode.DARK   to "🌙 Dark",
        BoxPayThemeMode.SYSTEM to "⚙ System",
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "SDK Theme",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, Color(0xFFD0D0D0), RoundedCornerShape(8.dp)),
            horizontalArrangement = Arrangement.Start
        ) {
            options.forEachIndexed { index, (mode, label) ->
                val isSelected = mode == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(
                            if (isSelected) Color(0xFF1CA672) else Color.Transparent
                        )
                        .clickable { onSelect(mode) }
                        .then(
                            // left/right borders between segments
                            if (index > 0) Modifier.border(
                                width = 1.dp,
                                color = Color(0xFFD0D0D0),
                                shape = RoundedCornerShape(0.dp)
                            ) else Modifier
                        )
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isSelected) Color.White else Color(0xFF4F4D55)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColorPickerField(
    label: String,
    selectedColor: String,
    onColorChange: (String) -> Unit,
    presetColors: List<Pair<String, String?>>,
    dropdownExpanded: Boolean,
    onDropdownExpandChange: (Boolean) -> Unit
) {
    val isCustom = presetColors.none { it.second == selectedColor }
    val parsedColor = remember(selectedColor) {
        try { Color(selectedColor.toColorInt()) }
        catch (_: Exception) { Color.Transparent }
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {

        Text(text = label, fontSize = 14.sp, fontWeight = FontWeight.Medium)

        // ── Dropdown ───────────────────────────────────────────
        ExposedDropdownMenuBox(
            expanded = dropdownExpanded,
            onExpandedChange = onDropdownExpandChange
        ) {
            OutlinedTextField(
                value = presetColors.find { it.second == selectedColor }?.first ?: "Custom",
                onValueChange = {},
                readOnly = true,
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(parsedColor)
                                .border(1.dp, Color.LightGray, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded)
                    }
                },
                shape    = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().menuAnchor(),
                textStyle = TextStyle( fontSize = 16.sp, color = Color(0xFF0A090B))
            )

            ExposedDropdownMenu(
                expanded = dropdownExpanded,
                onDismissRequest = { onDropdownExpandChange(false) }
            ) {
                presetColors.forEach { (name, hex) ->
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (hex != null) {
                                                try { Color(hex.toColorInt()) }
                                                catch (_: Exception) { Color.Transparent }
                                            } else Color.Transparent
                                        )
                                        .border(1.dp, Color.LightGray, CircleShape)
                                )
                                Text(text = name,  fontSize = 14.sp)
                                if (hex != null) {
                                    Text(text = hex, fontSize = 12.sp, color = Color.Gray)
                                }
                            }
                        },
                        onClick = {
                            onColorChange(hex ?: selectedColor)
                            onDropdownExpandChange(false)
                        }
                    )
                }
            }
        }

        // ── Custom hex input (shown when Custom is selected or no preset matches) ──
        if (isCustom || presetColors.find { it.second == selectedColor }?.first == "Custom") {
            OutlinedTextField(
                value = selectedColor,
                onValueChange = { new ->
                    val clean = if (new.startsWith("#")) new else "#$new"
                    onColorChange(clean)
                },
                label = { Text("Hex value",  fontSize = 14.sp) },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(parsedColor)
                            .border(1.dp, Color.LightGray, CircleShape)
                    )
                },
                shape     = RoundedCornerShape(8.dp),
                modifier  = Modifier.fillMaxWidth().height(62.dp),
                textStyle = TextStyle( fontSize = 16.sp, color = Color(0xFF0A090B)),
                maxLines  = 1
            )
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MultiSelectPaymentMethodDropdown(
    selectedMethods: Set<String>,
    availableMethods: List<String>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelectionChanged: (Set<String>) -> Unit
) {

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange
    ) {

        OutlinedTextField(
            value = if (selectedMethods.isEmpty()) {
                "All Payment Methods (Checkout)"
            } else {
                selectedMethods.joinToString(", ")
            },
            onValueChange = {},
            readOnly = true,
            label = {
                Text(
                    "Payment Methods",
                )
            },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(
                    expanded = expanded
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                onExpandedChange(false)
            }
        ) {

            availableMethods.forEach { method ->

                val isSelected = method in selectedMethods

                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            androidx.compose.material3.Checkbox(
                                checked = isSelected,
                                onCheckedChange = null
                            )

                            Spacer(
                                modifier = Modifier.width(8.dp)
                            )

                            Text(
                                text = method,
                            )
                        }
                    },
                    onClick = {

                        val updated = selectedMethods.toMutableSet()

                        if (isSelected) {
                            updated.remove(method)
                        } else {
                            updated.add(method)
                        }

                        onSelectionChanged(updated)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontFamilyDropdown(
    selected: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit
) {
    // Label shown to the user → value sent to the SDK (lowercase to match the catalog)
    val options = listOf(
        "None" to "",
        "Default" to "poppins",
        "Arial" to "arial",
        "NotoSans" to "notosans",
    )

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text("Font Family") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(8.dp),
            textStyle = TextStyle( fontSize = 16.sp, color = Color(0xFF0A090B)),
            modifier = Modifier.fillMaxWidth().menuAnchor()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) }
        ) {
            options.forEach { (label, _) ->
                DropdownMenuItem(
                    text = { Text(label, fontSize = 14.sp) },
                    onClick = {
                        onSelect(label)          // store the label for display
                        onExpandedChange(false)
                    }
                )
            }
        }
    }
}
