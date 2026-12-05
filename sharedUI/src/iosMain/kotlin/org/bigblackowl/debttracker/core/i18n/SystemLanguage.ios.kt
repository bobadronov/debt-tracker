package org.bigblackowl.debttracker.core.i18n

import platform.Foundation.NSLocale
import platform.Foundation.preferredLanguages

/** First preferred language (e.g. `uk-UA` → `uk`) — what iOS uses to pick an app's localization. */
actual fun systemLanguageCode(): String =
    (NSLocale.preferredLanguages.firstOrNull() as? String)?.substringBefore('-').orEmpty()
