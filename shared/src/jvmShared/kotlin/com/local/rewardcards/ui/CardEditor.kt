package com.local.rewardcards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.google.zxing.BarcodeFormat
import com.local.rewardcards.Barcodes
import com.local.rewardcards.CardPreset
import com.local.rewardcards.CardTheme
import com.local.rewardcards.LoyaltyCard

private val SwatchSize = 36.dp
private val SwatchRowHeight = 44.dp
private const val SWATCH_ROWS = 2
private val ButtonPadding = 12.dp
private val ButtonVerticalPadding = 8.dp
private val ButtonTouchWidth = 48.dp

private val ACCENT_CHOICES = listOf(
    0xFFC73E13, 0xFFE65F50, 0xFFE91E63, 0xFF5A2A82, 0xFF1565C0, 0xFF00796B, 0xFF2E7D32, 0xFFEF6C00, 0xFF6D4C41, 0xFF37474F,
).map { it.toInt() }

private const val CHECK_WIDTH = 500
private const val CHECK_HEIGHT = 150

/** Shortens what was typed or pasted at the cursor until the text fits, and never the text around it. */
fun limitInsertion(old: TextFieldValue, new: TextFieldValue, limit: Int): TextFieldValue {
    val excess = new.text.length - limit
    if (excess <= 0 || new.text.length <= old.text.length) return new
    val end = new.selection.max
    val start = old.selection.min.coerceAtMost(end)
    val fitting = new.text.substring(start, end).dropLast(excess).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }
    val text = new.text.take(start) + fitting + new.text.drop(end)
    return if (text.length <= limit) TextFieldValue(text, TextRange(start + fitting.length)) else old
}

private fun fieldOf(text: String?) = TextFieldValue(text.orEmpty(), TextRange(text.orEmpty().length))

data class CardDraft(val id: String, val name: String, val color: Int, val memberCode: String)

@Composable
internal fun CardEditor(
    existing: LoyaltyCard?,
    onCancel: () -> Unit,
    onSave: (LoyaltyCard) -> Unit,
    onFromScreenshot: (CardDraft) -> Unit,
) {
    var nameField by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(fieldOf(existing?.name)) }
    val name = nameField.text
    var color by rememberSaveable { mutableIntStateOf(existing?.accentColor ?: ACCENT_CHOICES.first()) }
    var format by rememberSaveable { mutableStateOf(Barcodes.writableFormat(existing?.format ?: BarcodeFormat.CODE_128)) }
    var number by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(fieldOf(existing?.value)) }
    var code by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(fieldOf(existing?.memberCode)) }
    var nameError by rememberSaveable { mutableStateOf<String?>(null) }
    var numberError by rememberSaveable { mutableStateOf<String?>(null) }
    var codeError by rememberSaveable { mutableStateOf<String?>(null) }

    fun validDraft(): CardDraft? {
        val wanted = CardTheme.memberCodeLengthFor(name)
        val typed = code.text.trim()
        nameError = if (LoyaltyCard.trimmed(name).isEmpty()) "Give the card a name" else null
        codeError = when {
            typed.isEmpty() || (LoyaltyCard.isValidMemberCode(typed) && (wanted == 0 || typed.length == wanted)) -> null
            wanted > 0 -> "Enter the $wanted-digit code"
            else -> "Use 1 to ${LoyaltyCard.MAX_MEMBER_CODE_LENGTH} digits"
        }
        return if (nameError == null && codeError == null) CardDraft(existing?.id ?: LoyaltyCard.newId(), LoyaltyCard.trimmed(name), color, typed) else null
    }

    fun save() {
        val draft = validDraft()
        val value = LoyaltyCard.normalizeManualValue(number.text, format)
        numberError = when {
            value.isEmpty() -> "Enter the card number"
            !Barcodes.canEncode(value, format) -> "This is not a valid ${Barcodes.label(format)} value"
            else -> null
        }
        if (draft == null || numberError != null) return
        val card = LoyaltyCard(draft.id, draft.name, draft.color, value, format, draft.memberCode)
        try {
            Barcodes.render(card, CHECK_WIDTH, CHECK_HEIGHT)
        } catch (_: IllegalArgumentException) {
            numberError = "This number cannot be turned into a barcode"
            return
        }
        onSave(card)
    }

    AlertDialog(
        onDismissRequest = onCancel,
        modifier = Modifier.exposeTags(),
        title = { Text(if (existing == null) "Add card" else "Edit ${existing.name}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                NameField(nameField, nameError) { typed ->
                    val before = nameField.text
                    nameField = limitInsertion(nameField, typed, LoyaltyCard.MAX_NAME_LENGTH)
                    // Choosing a known brand picks its colour, unless this is an edit of an existing card.
                    if (existing == null && nameField.text != before) CardPreset.fromDisplayName(nameField.text)?.let { color = it.accentColor }
                }
                Swatches(existing?.accentColor ?: ACCENT_CHOICES.first(), color) { color = it }
                Label("Barcode format", 13, LocalRewardColors.current.inkMuted, Modifier.padding(top = 12.dp).id("card_format_label"))
                FormatField(format) { format = it }
                Field(
                    id = "card_number_input",
                    label = "Card number or code",
                    value = number,
                    error = numberError,
                    keyboard = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = if (Barcodes.isNumeric(format)) KeyboardType.Number else KeyboardType.Text,
                    ),
                    mono = true,
                ) { number = limitInsertion(number, it, LoyaltyCard.MAX_VALUE_LENGTH) }
                val digits = CardTheme.memberCodeLengthFor(name)
                Field(
                    id = "card_code_input",
                    label = if (digits > 0) "$digits-digit member code for the till" else "Member code for the till (optional)",
                    value = code,
                    error = codeError,
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Number),
                ) { code = it }
                Label(
                    "Type the number printed under the barcode, or use a screenshot to detect the number and format automatically.",
                    13,
                    LocalRewardColors.current.inkMuted,
                    Modifier.padding(top = 8.dp).id("card_help"),
                )
            }
        },
        confirmButton = {
            FlowRow(Modifier.fillMaxWidth()) {
                TextButton(onClick = { validDraft()?.let(onFromScreenshot) }, contentPadding = PaddingValues(0.dp, ButtonVerticalPadding, ButtonPadding, ButtonVerticalPadding)) { Text("From screenshot") }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel, modifier = Modifier.id("card_cancel")) { Text("Cancel") }
                    // Material pads the button to 58 dp, or to 48 dp for touch, and centres the word away from the fields' edge.
                    TextButton(
                        onClick = ::save,
                        modifier = Modifier.id("card_save").defaultMinSize(minWidth = ButtonTouchWidth),
                        contentPadding = PaddingValues(ButtonPadding, ButtonVerticalPadding, 0.dp, ButtonVerticalPadding),
                    ) { Text("Save", Modifier.defaultMinSize(minWidth = ButtonTouchWidth - ButtonPadding), textAlign = TextAlign.End) }
                }
            }
        },
    )
}

@Composable
private fun Field(
    id: String,
    label: String,
    value: TextFieldValue,
    error: String?,
    keyboard: KeyboardOptions,
    mono: Boolean = false,
    onChange: (TextFieldValue) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).id(id),
        textStyle = TextStyle(fontFamily = if (mono) FontFamily.Monospace else FontFamily.SansSerif, color = LocalRewardColors.current.ink),
        label = { Text(label) },
        supportingText = error?.let { { Text(it) } },
        isError = error != null,
        keyboardOptions = keyboard,
        singleLine = true,
    )
}

@Composable
private fun NameField(field: TextFieldValue, error: String?, onChange: (TextFieldValue) -> Unit) {
    val name = field.text
    var suggesting by rememberSaveable { mutableStateOf(false) }
    val matches = CardPreset.suggestions(name)
    Box {
        Field("card_name_input", "Card name, e.g. Flybuys", field, error, KeyboardOptions(capitalization = KeyboardCapitalization.Words)) {
            if (it.text != name) suggesting = true
            onChange(it)
        }
        DropdownMenu(suggesting && matches.isNotEmpty(), { suggesting = false }, properties = PopupProperties(focusable = false)) {
            matches.forEach { preset ->
                DropdownMenuItem(text = { Text(preset) }, onClick = {
                    onChange(fieldOf(preset))
                    suggesting = false
                })
            }
        }
    }
}

@Composable
private fun Swatches(original: Int, selected: Int, onSelect: (Int) -> Unit) {
    val colors = LocalRewardColors.current
    val palette = if (original in ACCENT_CHOICES) ACCENT_CHOICES else listOf(original) + ACCENT_CHOICES
    val perRow = (palette.size + SWATCH_ROWS - 1) / SWATCH_ROWS
    Column(Modifier.padding(top = 10.dp)) {
        palette.withIndex().chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { (index, choice) ->
                    val chosen = choice == selected
                    Box(
                        Modifier.size(SwatchSize, SwatchRowHeight).id("card_swatch_$index").clickable { onSelect(choice) }.semantics {
                            contentDescription = "Colour"
                            this.selected = chosen
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(SwatchSize).background(Color(choice), CircleShape)
                                .border(if (chosen) 4.dp else 1.dp, if (chosen) colors.ink else colors.swatchRing, CircleShape),
                        )
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.width(SwatchSize)) }
            }
        }
    }
}

@Composable
private fun FormatField(format: BarcodeFormat, onSelect: (BarcodeFormat) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val colors = LocalRewardColors.current
    val shape = RoundedCornerShape(4.dp)
    Box(Modifier.padding(top = 6.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).border(1.dp, colors.inkMuted, shape).clickable { open = true }
                .padding(horizontal = 16.dp).id("card_format_input"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(Barcodes.label(format), color = colors.ink)
            Text("▾", color = colors.inkMuted)
        }
        DropdownMenu(open, { open = false }) {
            Barcodes.MANUAL_FORMATS.forEach { choice ->
                DropdownMenuItem(text = { Text(Barcodes.label(choice)) }, onClick = {
                    onSelect(choice)
                    open = false
                })
            }
        }
    }
}
