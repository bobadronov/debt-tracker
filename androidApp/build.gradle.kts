import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.android.application)
}

// Version is defined once in /version.properties and shared by every target (spec: single source of truth).
private val versionProps = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
// java.util.Properties does no interpolation, so resolve the `$VERSION_CODE` placeholder that
// version.properties uses in VERSION_NAME (`1.0.$VERSION_CODE`) — the code is the single number to bump.
private val appVersionCode: Int = versionProps.getProperty("VERSION_CODE").trim().toInt()
private val appVersionName: String = versionProps.getProperty("VERSION_NAME").trim()
    .replace($$"${VERSION_CODE}", appVersionCode.toString())
    .replace($$"$VERSION_CODE", appVersionCode.toString())

// Release signing comes from env vars (CI secrets) — never hardcoded/committed.
// Missing/blank env vars → release build stays unsigned locally, but fails fast in CI
// (see the task-execution check below `android {}`) instead of silently shipping unsigned.
private val releaseKeystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
private val releaseKeystorePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
private val releaseKeyAlias = System.getenv("ANDROID_KEY_ALIAS")
private val releaseKeyPassword = System.getenv("ANDROID_KEY_PASSWORD")
private val hasReleaseSigning = !releaseKeystorePath.isNullOrBlank() &&
        !releaseKeystorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank()

android {
    namespace = "org.bigblackowl.debttracker.androidApp"
    // 37.1: Compose Multiplatform 1.13 (ui-test-android) requires compiling against API 37.1+.
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        minSdk = 26 // Biometric API stability (spec §2)
        targetSdk = 37

        applicationId = "org.bigblackowl.debttracker.androidApp"
        versionCode = appVersionCode
        versionName = appVersionName
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }

            // AGP 9.3+ unified optimizer DSL (developer.android.com/topic/performance/app-optimization):
            // turns on R8 code shrinking + optimization + obfuscation AND optimized resource
            // shrinking in one switch, with the default Android keep rules
            // (equivalent to proguard-android-optimize.txt) built in.
            // App/library keep rules R8 can't infer live in src/main/keepRules/*.keep.
            optimization {
                enable = true
            }
        }
    }
}

// Checked at task-execution time (not above, during `android {}` configuration) because Gradle
// configures every module in this multi-project build regardless of which task was requested —
// an eager check there would fail CI builds of desktopApp/webApp too, which never touch Android
// signing at all.
if (!hasReleaseSigning && System.getenv("CI") == "true") {
    tasks.matching { it.name == "assembleRelease" || it.name == "bundleRelease" }.configureEach {
        doFirst {
            throw GradleException(
                "Release signing is required in CI. " +
                        "Configure ANDROID_KEYSTORE_PATH, " +
                        "ANDROID_KEYSTORE_PASSWORD, " +
                        "ANDROID_KEY_ALIAS and ANDROID_KEY_PASSWORD."
            )
        }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_21) }
}

dependencies {
    implementation(project(":sharedUI"))
    implementation(libs.androidx.activityCompose)
    // AppActivity extends FragmentActivity directly — declare fragment explicitly instead of
    // leaning on a transitive copy (:sharedUI's androidMain has it as `implementation`, which
    // an Android library does NOT expose to consumers, so androidApp otherwise resolves an
    // older transitive fragment and its androidx.core.app supertypes go unresolved in the IDE).
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.koin.android)
    debugImplementation(libs.compose.ui.tooling) // ComposeViewAdapter — needed by the IDE Preview panel renderer
    implementation(libs.bignum) // DebtSummaryWidgetProvider computes BigDecimal sums (sumByCurrency) for the widget
    implementation(libs.qr.kit) // AppContext.set(...) in DebtTrackerApplication (QRKit setup requirement)
    implementation(libs.coil) // DebtTrackerApplication tunes the singleton Coil ImageLoader (memory-cache sizing)
}
