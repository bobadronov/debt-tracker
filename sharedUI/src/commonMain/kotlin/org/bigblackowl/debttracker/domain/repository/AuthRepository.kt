package org.bigblackowl.debttracker.domain.repository

import kotlinx.coroutines.flow.StateFlow

/** Account+Sync (spec §1.1, §5) — Local-only mode simply never calls these methods. */
interface AuthRepository {
    val isAuthenticated: StateFlow<Boolean>
    val currentUserId: String?

    /** Session email (`auth.users.email`) — immutable here, changing the email requires a separate confirmation flow. */
    val email: StateFlow<String?>

    /** `profiles.display_name` — null until authenticated or the name isn't set. */
    val displayName: StateFlow<String?>

    /** `profiles.phone` — null until authenticated or the phone isn't set (as opposed to a debtor/creditor contact's phone). */
    val phone: StateFlow<String?>

    /** Account photo URL (`profiles.avatar_url`) — null until authenticated or the photo isn't uploaded. */
    val avatarUrl: StateFlow<String?>

    suspend fun signUp(email: String, password: String): Result<Unit>
    suspend fun signIn(email: String, password: String): Result<Unit>

    /**
     * "Forgot password" step 1: emails a one-time recovery code (the Supabase "Reset Password"
     * template must include `{{ .Token }}`). Code-based rather than link-based so it works the same on
     * every platform, Desktop included (no deep link there). Succeeds for unknown emails too
     * (anti-enumeration).
     */
    suspend fun sendPasswordResetCode(email: String): Result<Unit>

    /** "Forgot password" step 2: verifies [code], which signs the user in, then sets [newPassword]. */
    suspend fun resetPasswordWithCode(email: String, code: String, newPassword: String): Result<Unit>

    suspend fun signOut()

    /** Uploads the photo to Storage (`avatars/{userId}/avatar.{fileExtension}`) and stores the URL in [avatarUrl]/`profiles.avatar_url`. */
    suspend fun updateAvatar(bytes: ByteArray, fileExtension: String): Result<String>

    /** Updates `profiles.display_name`/`profiles.phone` together (Edit Account screen) — an empty phone is stored as null. */
    suspend fun updateProfile(displayName: String, phone: String?): Result<Unit>
}
