package org.bigblackowl.debttracker.core.i18n

/**
 * ISO 639 language code of the OS locale, read at call time — for code outside composition
 * (ViewModels, background workers) that resolves [Strings] on demand. Composables use
 * `LocalLocale.current` instead, which recomposes when the system language changes.
 */
expect fun systemLanguageCode(): String
