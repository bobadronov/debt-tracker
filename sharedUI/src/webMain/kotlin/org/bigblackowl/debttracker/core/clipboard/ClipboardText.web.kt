package org.bigblackowl.debttracker.core.clipboard

import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard

/**
 * Not read on Web: the async Clipboard API asks the user for permission, which would pop up on
 * every form just to offer a paste hint. Same behaviour as the old `ClipboardManager.getText()`,
 * which always returned null in the browser.
 */
actual suspend fun Clipboard.readPlainText(): String? = null

actual fun plainTextClipEntry(text: String): ClipEntry = ClipEntry.withPlainText(text)
