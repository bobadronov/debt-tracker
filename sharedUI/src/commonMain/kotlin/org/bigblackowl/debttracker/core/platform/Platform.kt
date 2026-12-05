package org.bigblackowl.debttracker.core.platform

/**
 * Determines the sign-in protection mechanism: Android/iOS/Desktop — biometrics where the device has
 * them (Desktop via Koncierge: Windows Hello / Touch ID / fprintd), otherwise a PIN; Web — no app lock
 * at all (the mandatory sign-in already serves as the entry barrier).
 */
enum class AppPlatform { ANDROID, IOS, DESKTOP, WEB }

expect val currentPlatform: AppPlatform
