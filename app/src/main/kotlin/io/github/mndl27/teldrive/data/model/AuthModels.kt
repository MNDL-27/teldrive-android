package io.github.mndl27.teldrive.data.model

import io.github.mndl27.teldrive.core.storage.Credential

/**
 * Credential kinds a user can paste or enter on the sign-in screen (`D-08`).
 *
 * Kept distinct from the OpenAPI `SecurityScheme` names so the UI never depends on generated code.
 */
enum class PersonalCredentialType {
    ApiKey,
    BearerJwt,
}

/**
 * Identity behind the stored credential, as reported by `GET /v1/me` or the `1.8.3` session check.
 */
data class VerifiedSessionUser(
    val displayName: String? = null,
    val username: String? = null,
)

/**
 * Every failure the sign-in flow can surface, with no transport detail attached.
 *
 * Repositories map `IOException`, HTTP status codes, TLS failures, and storage errors into these
 * cases so `feature/auth/` renders copy from `03-UI-SPEC.md` without inspecting exceptions.
 */
sealed interface AuthFailure {
    data object BlankInput : AuthFailure

    data object InvalidCredential : AuthFailure

    data object InvalidTwoFactorPassword : AuthFailure

    data object QrExpired : AuthFailure

    data object ConnectionLost : AuthFailure

    data object BlockedRedirect : AuthFailure

    data object CleartextConsentRequired : AuthFailure

    data class TlsCertificateError(val isLocalHost: Boolean) : AuthFailure

    data object NetworkError : AuthFailure

    data object StorageError : AuthFailure

    /** The server answered successfully but with a body the client could not decode. */
    data object UnexpectedResponse : AuthFailure
}

/** Result of a one-shot auth call such as `Verify session` or a credential paste. */
sealed interface AuthResult<out T> {
    data class Success<T>(val value: T) : AuthResult<T>

    data class Failure(val failure: AuthFailure) : AuthResult<Nothing>
}

/**
 * Steps of the Telegram QR sign-in flow, emitted in order by the auth repositories.
 *
 * [QrReady] carries the server-supplied `tg://login?token=...` string; [TwoFactorRequired] is the
 * `2.0.14` `password_required` state and the `1.8.3` WebSocket `2FA required` message alike.
 */
sealed interface AuthQrEvent {
    data class QrReady(val qrUrl: String, val isScanning: Boolean = false) : AuthQrEvent

    data class TwoFactorRequired(val flowId: String? = null) : AuthQrEvent

    data class TwoFactorRejected(val failure: AuthFailure) : AuthQrEvent

    data class Completed(val credential: Credential) : AuthQrEvent

    data class Failed(val failure: AuthFailure, val isExpired: Boolean = false) : AuthQrEvent

    /** The server accepted a phone-code request and issued this hash for the matching sign-in. */
    data class PhoneCodeSent(val phoneCodeHash: String) : AuthQrEvent

    /** The server rejected a submitted phone login code; the user may enter the latest code. */
    data object PhoneCodeRejected : AuthQrEvent
}
