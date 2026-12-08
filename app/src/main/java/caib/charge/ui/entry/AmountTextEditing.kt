package caib.charge.ui.entry

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import caib.charge.domain.AmountExpressionEngine

/** Keypad edits the selected range; the existing engine still validates the full result. */
internal fun editAmount(value: TextFieldValue, key: Char?): TextFieldValue {
    val start = value.selection.min.coerceIn(0, value.text.length)
    val end = value.selection.max.coerceIn(start, value.text.length)
    val prefix = value.text.take(start)
    val suffix = value.text.drop(end)
    if (key == null) {
        val kept = if (start == end) prefix.dropLast(1) else prefix
        return TextFieldValue(kept + suffix, TextRange(kept.length))
    }
    val inserted = AmountExpressionEngine.append(prefix, key)
    // A rejected leading operator/duplicate decimal must not erase a selected range.
    if (inserted == prefix) return value
    val next = inserted + suffix
    if (next.length > 48) return value
    return TextFieldValue(next, TextRange(inserted.length))
}
