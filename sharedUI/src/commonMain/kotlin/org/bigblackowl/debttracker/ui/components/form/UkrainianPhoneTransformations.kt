package org.bigblackowl.debttracker.ui.components.form

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.insert
import org.bigblackowl.debttracker.domain.validation.UA_PHONE_NATIONAL_LEN
import org.bigblackowl.debttracker.domain.validation.sanitizePhoneInput

private const val PREFIX = "+380 "

/** Digit-group boundaries of `XX XXX XX XX`, as offsets into the bare 9-digit number. */
private val GROUP_BREAKS = intArrayOf(2, 5, 7)

/**
 * Keeps the phone field's *stored* text the bare 9-digit national number: whatever is typed or
 * pasted (`0XX…`, `+380…`, separators) goes through [sanitizePhoneInput].
 */
internal object UkrainianPhoneInputTransformation : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val raw = asCharSequence().toString()
        val sanitized = sanitizePhoneInput(raw)
        if (sanitized != raw) replace(0, length, sanitized)
    }
}

/**
 * Renders the stored digits as `+380 XX XXX XX XX`. Only inserts (plus a defensive drop of
 * anything that isn't one of the first 9 digits), so the cursor/selection mapping between stored
 * and displayed text is handled by the text field itself.
 */
internal object UkrainianPhoneOutputTransformation : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        var i = 0
        var digits = 0
        while (i < length) {
            if (!charAt(i).isDigit() || digits >= UA_PHONE_NATIONAL_LEN) {
                delete(i, i + 1)
            } else {
                digits++
                i++
            }
        }
        for (pos in GROUP_BREAKS.reversed()) if (length > pos) insert(pos, " ")
        insert(0, PREFIX)
    }
}
