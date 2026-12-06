/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.kmp.frontend

/**
 * Signs a person in at an external provider, in whatever way the platform can.
 *
 * An interface rather than an `expect` declaration, for the same reason [FilePicker] is one: an `expect` obliges every
 * target the module compiles to supply an `actual`, and the target set here is chosen by the consumer's build. The four
 * platforms do this through APIs that share no supertype — Android opens a Custom Tab, iOS an
 * `ASWebAuthenticationSession`, desktop the system browser with a loopback listener, a browser a redirect or a popup —
 * so a missing `actual` would fail the build of a target that merely has no federated sign-in.
 *
 * **A redirect flow is not a screen.** The person leaves the application, authenticates somewhere the application
 * cannot see, and comes back through a URL. Nothing about that fits a Composable, which is why this is a suspending
 * call that returns an outcome rather than a button that renders one.
 *
 * Against a server in the framework's broker mode, [BrokerFederatedSignIn] is the implementation: it drives the round
 * trip through an [AuthorizationBrowser] — one ships for each platform — and hands the credential it receives to a
 * [FederatedTokenAdoption], which keeps it where the generated clients read theirs or in the app's own session, and may
 * still refuse it. Any other implementation remains welcome — an AppAuth-style library is a perfectly good answer, and
 * which browser surface to use and how the redirect URI is registered stay deployment decisions.
 *
 * ```kotlin
 * val signIn = FederatedSignIn { provider ->
 *     when (val result = customTabs.authenticate(authorizeUrl(provider))) {
 *         is Completed -> FederatedSignInResult.Succeeded
 *         is Dismissed -> FederatedSignInResult.Cancelled
 *         is Failed -> FederatedSignInResult.Failed(FederatedFailureKind.BROWSER, result.message)
 *     }
 * }
 * ```
 *
 * @see FederatedConnection
 */
public fun interface FederatedSignIn {

    /**
     * Takes the person to the provider and reports what came back.
     *
     * The provider is named by its **registration id** — `google`, `github`, the same identifier the server registered
     * it under — rather than by a URL, so the client never holds an authorization endpoint and cannot be pointed at a
     * different one.
     *
     * @param provider the provider's registration id.
     * @return what happened, which the caller renders rather than interprets.
     */
    public suspend fun authenticate(provider: String): FederatedSignInResult
}

/**
 * What a federated sign-in attempt came back with.
 *
 * A sealed hierarchy rather than a boolean, because a renderer must treat the three outcomes differently and an
 * exhaustive `when` makes it say how: a cancellation is the person changing their mind and needs no message at all,
 * while a failure does.
 */
public sealed interface FederatedSignInResult {

    /**
     * The provider authenticated the person and the server accepted them.
     *
     * Carries nothing. Whether the session is a cookie the transport now holds or a token it stored is the platform
     * implementation's business, and a screen that reads credentials off this is one that has to change when the
     * deployment does.
     */
    public data object Succeeded : FederatedSignInResult

    /**
     * The person dismissed the provider without signing in.
     *
     * Distinct from [Failed] because it is not an error: a screen reporting "sign-in failed" to somebody who
     * deliberately closed the tab is telling them something untrue.
     */
    public data object Cancelled : FederatedSignInResult

    /**
     * The attempt failed.
     *
     * The [kind] is a closed set a screen maps to its own translated words; free text cannot be translated by whoever
     * renders it. A refusal from the server's account link arrives as [FederatedFailureKind.REFUSED], indistinguishable
     * from any other refusal — deliberately, since telling them apart would tell a caller whether an account exists. A
     * credential the app could not keep arrives as whatever [Failed] its [FederatedTokenAdoption] returned.
     *
     * ```kotlin
     * val message = when (result.kind) {
     *     FederatedFailureKind.OFFLINE -> text.offline
     *     else -> text.signInFailed
     * }
     * ```
     *
     * @property kind what went wrong, for the screen to put into words.
     * @property detail what went wrong in the implementation's own terms, for a log; never shown as is.
     */
    public data class Failed(public val kind: FederatedFailureKind, public val detail: String? = null) :
        FederatedSignInResult
}

/**
 * The closed set of reasons a federated sign-in or connection can fail for.
 *
 * An enum rather than a message, so a screen renders each in its own language and an exhaustive `when` makes it decide
 * what to say for every one.
 *
 * ```kotlin
 * FederatedSignInResult.Failed(FederatedFailureKind.OFFLINE)
 * ```
 */
public enum class FederatedFailureKind {

    /** The server was not reached. */
    OFFLINE,

    /** The server or the provider refused, for a reason deliberately not given. */
    REFUSED,

    /** The provider account already opens another account, or this account already has one there. */
    TAKEN,

    /** The sign-in page could not be opened, or its result could not be received. */
    BROWSER,

    /**
     * The redirect did not carry this attempt's `state`: it answers some other request, possibly one somebody else
     * started to sign this application in as them.
     */
    FOREIGN_REDIRECT,

    /** Nothing above fits. Deliberately last, and deliberately vague to a user. */
    UNKNOWN,
}

/**
 * Attaches a provider to the account that is already signed in.
 *
 * The peer of [FederatedSignIn] for a person who has an account and wants to sign in with a provider next time. Kept a
 * separate seam rather than a second method on [FederatedSignIn] because a deployment may offer sign-in through a
 * provider without offering to connect one, and an interface whose implementation must answer "not supported" is a
 * capability the type system cannot see.
 *
 * Connecting is the safe way to link a provider to an existing account: the person proves they own the account by being
 * signed in to it, so nothing has to be matched on an email address.
 *
 * ```kotlin
 * val connection = FederatedConnection { provider, accessToken ->
 *     authClient.connect(provider, accessToken)
 * }
 * when (connection.connect("github", session.accessToken)) {
 *     is FederatedSignInResult.Succeeded -> showConnected()
 *     is FederatedSignInResult.Cancelled -> Unit
 *     is FederatedSignInResult.Failed -> showFailure()
 * }
 * ```
 */
public fun interface FederatedConnection {

    /**
     * Takes the signed-in person to the provider and attaches what comes back to their account.
     *
     * A provider account that already opens another account fails with [FederatedFailureKind.TAKEN].
     *
     * @param provider the provider's registration id.
     * @param accessToken the signed-in session's access token, proving whose account to attach to.
     * @return what happened, which the caller renders rather than interprets.
     */
    public suspend fun connect(provider: String, accessToken: String): FederatedSignInResult
}
