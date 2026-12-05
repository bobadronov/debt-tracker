package org.bigblackowl.debttracker.core.clipboard

import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard

/**
 * Plain-text bridge over Compose's [Clipboard]: `ClipEntry` has no public multiplatform way to read
 * or build plain text (its content is a per-platform type), so each platform maps it here.
 */
expect suspend fun Clipboard.readPlainText(): String?

/** A [ClipEntry] holding [text], for [Clipboard.setClipEntry]. */
expect fun plainTextClipEntry(text: String): ClipEntry

suspend fun Clipboard.setPlainText(text: String) = setClipEntry(plainTextClipEntry(text))
