package org.bigblackowl.debttracker.core.di

import com.russhwolf.settings.Settings
import dev.jordond.connectivity.Connectivity
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.SettingsSessionManager
import com.ucasoft.koncierge.Koncierge
import org.bigblackowl.debttracker.core.security.AppLockPinStore
import org.bigblackowl.debttracker.core.security.KonciergeAppLockPinStore
import org.bigblackowl.debttracker.core.notifications.AndroidLocalNotifier
import org.bigblackowl.debttracker.core.notifications.AndroidReminderScheduler
import org.bigblackowl.debttracker.core.notifications.LocalNotifier
import org.bigblackowl.debttracker.core.notifications.ReminderScheduler
import org.bigblackowl.debttracker.core.security.AndroidKeystoreStringCipher
import org.bigblackowl.debttracker.core.security.AndroidRestoreCredentialClient
import org.bigblackowl.debttracker.core.security.EncryptingSettings
import org.bigblackowl.debttracker.core.security.RestoreCredentialClient
import org.bigblackowl.debttracker.data.local.DebtTrackerDatabase
import org.bigblackowl.debttracker.data.local.buildDatabase
import org.bigblackowl.debttracker.data.repository.RoomCreditorRepository
import org.bigblackowl.debttracker.data.repository.RoomDebtorRepository
import org.bigblackowl.debttracker.data.sync.SyncCoordinator
import org.bigblackowl.debttracker.domain.repository.CreditorRepository
import org.bigblackowl.debttracker.domain.repository.DebtorRepository
import org.bigblackowl.debttracker.domain.sync.SyncStatusProvider
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

/** Android: Room-backed local storage + [SyncCoordinator] for Account+Sync. */
actual fun platformDataModule(): Module = module {
    single<DebtTrackerDatabase> { buildDatabase(androidContext()) }
    single { get<DebtTrackerDatabase>().debtorDao() }
    single { get<DebtTrackerDatabase>().debtTransactionDao() }
    single { get<DebtTrackerDatabase>().creditorDao() }
    single { get<DebtTrackerDatabase>().creditorTransactionDao() }
    single<Connectivity> { Connectivity { autoStart = true } } // native ConnectivityManager-based monitoring
    single { SyncCoordinator(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    single<SyncStatusProvider> { get<SyncCoordinator>() }
    single<DebtorRepository> { RoomDebtorRepository(get(), get(), get(), get(), get()) }
    single<CreditorRepository> { RoomCreditorRepository(get(), get(), get(), get(), get()) }
    single<LocalNotifier> { AndroidLocalNotifier(androidContext()) }
    single<ReminderScheduler> { AndroidReminderScheduler(androidContext()) }
    single<RestoreCredentialClient> { AndroidRestoreCredentialClient(androidContext()) }
    // Koncierge-backed PIN store; its Koncierge instance is only used for PIN storage here (no prompt), so the app context is enough.
    single<AppLockPinStore> { KonciergeAppLockPinStore(get(), Koncierge(androidContext())) }
    // Keystore-encrypted Supabase session (JWT + refresh token) — see EncryptingSettings.
    single<SessionManager> { SettingsSessionManager(settings = EncryptingSettings(Settings(), AndroidKeystoreStringCipher)) }
}

actual val requiresRemoteAuthGate: Boolean = false
