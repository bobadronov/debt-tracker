package org.bigblackowl.debttracker.core.i18n

import kotlinx.browser.window

actual fun systemLanguageCode(): String = window.navigator.language.substringBefore('-')
