package org.bigblackowl.debttracker.ui.components.form

import androidx.compose.foundation.text.input.TextFieldState
import kotlin.test.Test
import kotlin.test.assertEquals

class UkrainianPhoneTransformationsTest {

    private fun render(raw: String): String {
        var out = ""
        TextFieldState(raw).edit {
            with(UkrainianPhoneOutputTransformation) { transformOutput() }
            out = asCharSequence().toString()
        }
        return out
    }

    private fun input(raw: String): String {
        var out = ""
        TextFieldState(raw).edit {
            with(UkrainianPhoneInputTransformation) { transformInput() }
            out = asCharSequence().toString()
        }
        return out
    }

    @Test fun `empty input renders just the prefix`() = assertEquals("+380 ", render(""))
    @Test fun `single digit sits right after the prefix`() = assertEquals("+380 5", render("5"))
    @Test fun `two digits fill the operator-code group`() = assertEquals("+380 50", render("50"))
    @Test fun `three digits start the next group with a separator`() = assertEquals("+380 50 1", render("501"))
    @Test fun `nine digits render the full formatted number`() = assertEquals("+380 50 123 45 67", render("501234567"))
    @Test fun `digits beyond nine are dropped`() = assertEquals("+380 50 123 45 67", render("5012345679999"))
    @Test fun `non-digit characters are dropped`() = assertEquals("+380 50 123 45 67", render("50-123-45-67"))

    @Test fun `input keeps the bare national number`() = assertEquals("501234567", input("501234567"))
    @Test fun `input strips the trunk zero`() = assertEquals("501234567", input("0501234567"))
    @Test fun `input strips the country code and separators`() = assertEquals("501234567", input("+380 (50) 123-45-67"))
    @Test fun `input caps at nine digits`() = assertEquals("501234567", input("50123456789"))
}
