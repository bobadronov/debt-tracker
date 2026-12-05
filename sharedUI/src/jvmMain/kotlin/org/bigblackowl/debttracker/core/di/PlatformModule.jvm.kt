package org.bigblackowl.debttracker.core.di

import com.russhwolf.settings.Settings
import dev.jordond.connectivity.Connectivity
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.SettingsSessionManager
import com.ucasoft.koncierge.Koncierge
import org.bigblackowl.debttracker.core.security.AppLockPinStore
import org.bigblackowl.debttracker.core.security.KonciergeAppLockPinStore
import org.bigblackowl.debttracker.core.notifications.DesktopLocalNotifier
import org.bigblackowl.debttracker.core.notifications.InProcessReminderScheduler
import org.bigblackowl.debttracker.core.notifications.LocalNotifier
import org.bigblackowl.debttracker.core.notifications.ReminderScheduler
import org.bigblackowl.debttracker.core.security.DesktopSessionKeyCipher
import org.bigblackowl.debttracker.core.security.EncryptingSettings
import org.bigblackowl.debttracker.core.security.RestoreCredentialClient
import org.bigblackowl.debttracker.core.security.UnsupportedRestoreCredentialClient
import org.bigblackowl.debttracker.data.local.DebtTrackerDatabase
import org.bigblackowl.debttracker.data.local.buildDatabase
import org.bigblackowl.debttracker.data.repository.RoomCreditorRepository
import org.bigblackowl.debttracker.data.repository.RoomDebtorRepository
import org.bigblackowl.debttracker.data.sync.SyncCoordinator
import org.bigblackowl.debttracker.domain.repository.CreditorRepository
import org.bigblackowl.debttracker.domain.repository.DebtorRepository
import org.bigblackowl.debttracker.domain.sync.SyncStatusProvider
import org.koin.core.module.Module
import org.koin.dsl.module
import kotlin.time.Duration.Companion.seconds

/** Desktop: Room-backed local storage + [SyncCoordinator] for Account+Sync — identical wiring to Android/iOS. */
actual fun platformDataModule(): Module = module {
    single<DebtTrackerDatabase> { buildDatabase() }
    single { get<DebtTrackerDatabase>().debtorDao() }
    single { get<DebtTrackerDatabase>().debtTransactionDao() }
    single { get<DebtTrackerDatabase>().creditorDao() }
    single { get<DebtTrackerDatabase>().creditorTransactionDao() }
    // connectivity-device has no JVM target — HTTP-poll monitoring instead. Polled well below
    // the library's 5-minute default so a reconnect-triggered push (see SyncCoordinator) isn't
    // slower to notice than pushLoop()'s own 30s retry cadence.
    single<Connectivity> {
        Connectivity {
            autoStart = true
            pollingIntervalMs = 15.seconds
        }
    }
    single { SyncCoordinator(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    single<SyncStatusProvider> { get<SyncCoordinator>() }
    single<DebtorRepository> { RoomDebtorRepository(get(), get(), get(), get(), get()) }
    single<CreditorRepository> { RoomCreditorRepository(get(), get(), get(), get(), get()) }
    single<LocalNotifier> { DesktopLocalNotifier() }
    single<ReminderScheduler> { InProcessReminderScheduler(get(), get()) }
    single<RestoreCredentialClient> { UnsupportedRestoreCredentialClient }
    single<AppLockPinStore> { KonciergeAppLockPinStore(get(), Koncierge()) }
    // OS-credential-store-encrypted Supabase session (JWT + refresh token) — see EncryptingSettings.
    single<SessionManager> { SettingsSessionManager(settings = EncryptingSettings(Settings(), DesktopSessionKeyCipher)) }
}

actual val requiresRemoteAuthGate: Boolean = false
