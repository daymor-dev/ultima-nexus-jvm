/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.kmp.account

import dev.daymor.ultimanexus.kmp.client.KmpClientException
import dev.daymor.ultimanexus.kmp.client.KmpFailureKind
import dev.daymor.ultimanexus.kmp.client.KtorClientTransport
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** Tests that every route is sent where the server serves it, with the body it reads, and refusals are readable. */
class AccountClientTest {

    private val sent = mutableListOf<Pair<String, String>>()

    private val bodies = mutableMapOf<String, String>()

    private val languages = mutableListOf<String?>()

    private var answer: () -> Pair<HttpStatusCode, String> = { HttpStatusCode.NoContent to "" }

    private fun client(basePath: String = "/auth", language: String? = null): AccountClient {
        val engine = MockEngine { request ->
            sent += request.method.value to request.url.encodedPath
            bodies[request.url.encodedPath] = (request.body as? TextContent)?.text.orEmpty()
            languages += request.headers[HttpHeaders.AcceptLanguage]
            val (status, content) = answer()

            respond(content, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }

        return AccountClient(
            KtorClientTransport(HttpClient(engine), mapOf(AccountClient.DEFAULT_SERVICE to BASE_URL)),
            basePath = basePath,
            acceptLanguage = { language },
        )
    }

    private val tokenAnswer = """{"accessToken":"a","refreshToken":"r","expiresInSeconds":900,"tokenType":"Bearer"}"""

    @Test
    fun shouldSendEveryRouteToThePathAndMethodTheServerServes() = runTest {
        val client = client()
        answer = { HttpStatusCode.OK to tokenAnswer }

        client.signIn("u", "p")
        client.refresh("r")
        client.reauthenticate("p")
        client.changePassword("p", "c", "n")
        client.setFirstPassword("n")
        answer = { HttpStatusCode.NoContent to "" }
        client.signOut("r")
        client.signOutEverywhere()
        client.register("u", "e@example.com", "p")
        client.verifyEmail("c")
        client.resendVerification("e@example.com")
        client.forgotPassword("e@example.com")
        client.resetPassword("c", "n")
        client.requestPasswordChangeCode()
        client.deleteAccount()
        client.changeUsername("u2")
        client.requestEmailChange("e2@example.com")
        client.confirmEmailChange("c")
        client.reportEmailChange("c")
        answer = {
            HttpStatusCode.OK to
                """{"id":"1","username":"u","email":null,"emailVerified":false,"passwordSet":true,"roles":[]}"""
        }
        client.profile()
        answer = { HttpStatusCode.OK to """{"providers":[]}""" }
        client.providers()
        answer = { HttpStatusCode.NoContent to "" }
        client.removeProvider("google")

        val expected =
            listOf(
                "POST" to "/auth/sign-in",
                "POST" to "/auth/refresh",
                "POST" to "/auth/reauthenticate",
                "POST" to "/auth/password/change",
                "POST" to "/auth/password/set",
                "POST" to "/auth/sign-out",
                "POST" to "/auth/sign-out-all",
                "POST" to "/auth/register",
                "POST" to "/auth/email/verify",
                "POST" to "/auth/email/resend",
                "POST" to "/auth/password/forgot",
                "POST" to "/auth/password/reset",
                "POST" to "/auth/password/change/code",
                "DELETE" to "/auth/account",
                "POST" to "/auth/username/change",
                "POST" to "/auth/email/change",
                "POST" to "/auth/email/change/confirm",
                "POST" to "/auth/email/change/report",
                "GET" to "/auth/account",
                "GET" to "/auth/account/providers",
                "DELETE" to "/auth/account/providers/google",
            )

        assertEquals(expected, sent)
        assertEquals(
            AccountRoutes.all.toSet(),
            sent
                .map { (_, path) -> path.removePrefix("/auth").replace("/providers/google", "/providers/{provider}") }
                .toSet(),
            "every route of the module is reachable through the client",
        )
    }

    @Test
    fun shouldPrefixTheRoutesWithTheConfiguredMountPath() = runTest {
        answer = { HttpStatusCode.OK to tokenAnswer }

        client(basePath = "/api/auth/").signIn("u", "p")

        assertEquals(listOf("POST" to "/api/auth/sign-in"), sent)
    }

    @Test
    fun shouldRejectAMountPathThatCouldBeReadAsATemplate() {
        assertFailsWith<IllegalArgumentException> { client(basePath = "/{tenant}/auth") }
        assertFailsWith<IllegalArgumentException> { client(basePath = "auth") }
    }

    @Test
    fun shouldSendTheCredentialsAsTheServerReadsThem() = runTest {
        answer = { HttpStatusCode.OK to tokenAnswer }

        client().signIn("malcolm", "secret")

        assertEquals("""{"username":"malcolm","password":"secret"}""", bodies["/auth/sign-in"])
    }

    @Test
    fun shouldSendAnEmptyObjectWhenABrowserHasNoRefreshTokenToSend() = runTest {
        answer = { HttpStatusCode.OK to tokenAnswer }

        client().refresh(null)
        assertEquals("{}", bodies["/auth/refresh"])

        client().refresh("r-1")
        assertEquals("""{"refreshToken":"r-1"}""", bodies["/auth/refresh"])
    }

    @Test
    fun shouldOmitTheCurrentPasswordWhenTheSignInIsRecent() = runTest {
        client().changeUsername("new")

        assertEquals("""{"username":"new"}""", bodies["/auth/username/change"])

        client().changeUsername("new", "secret")

        assertEquals("""{"username":"new","currentPassword":"secret"}""", bodies["/auth/username/change"])
    }

    @Test
    fun shouldAskForMailsInTheLanguageOfTheCaller() = runTest {
        client(language = "ja").register("u", "e@example.com", "p")
        client().register("u", "e@example.com", "p")

        assertEquals(listOf("ja", null), languages)
    }

    @Test
    fun shouldReadTheRefusalTheServerReports() = runTest {
        answer = { HttpStatusCode.Unauthorized to """{"title":"sign_in_refused","status":401}""" }

        val failure = assertFailsWith<KmpClientException> { client().signIn("u", "p") }

        assertEquals(AccountRefusal.SIGN_IN_REFUSED, failure.accountRefusal())
    }

    @Test
    fun shouldReadTheStepUpChallengeAsItsOwnRefusal() = runTest {
        answer = { HttpStatusCode.Unauthorized to """{"title":"insufficient_user_authentication","status":401}""" }

        val failure = assertFailsWith<KmpClientException> { client().deleteAccount() }

        assertEquals(AccountRefusal.STEP_UP_REQUIRED, failure.accountRefusal())
    }

    @Test
    fun shouldReadTheRulesARequestBroke() = runTest {
        answer = {
            HttpStatusCode.BadRequest to
                """{"title":"invalid_account_request","status":400,"reasons":["Too short.","Too common."]}"""
        }

        val failure = assertFailsWith<KmpClientException> { client().register("u", "e@example.com", "p") }

        assertEquals(AccountRefusal.INVALID_REQUEST, failure.accountRefusal())
        assertEquals(listOf("Too short.", "Too common."), failure.accountReasons())
    }

    @Test
    fun shouldReportNoRefusalForAFailureThatIsNotTheAccountServers() = runTest {
        answer = { HttpStatusCode.BadGateway to "<html>bad gateway</html>" }

        val failure = assertFailsWith<KmpClientException> { client().verifyEmail("c") }

        assertNull(failure.accountRefusal())
        assertEquals(emptyList(), failure.accountReasons())
    }

    @Test
    fun shouldRaiseAClassifiedFailureWhenATokenRouteAnswersNothing() = runTest {
        answer = { HttpStatusCode.NoContent to "" }

        val failure = assertFailsWith<KmpClientException> { client().signIn("u", "p") }

        assertEquals(KmpFailureKind.SERVER_ERROR, failure.failure.kind)
    }

    @Test
    fun shouldNeverPrintASecret() {
        val tokens = AccountTokens("access-secret", "refresh-secret", 900)

        assertFalse(tokens.toString().contains("secret"), tokens.toString())
        assertFalse(SignInBody("malcolm", "pw-secret").toString().contains("secret"))
        assertFalse(RegisterBody("malcolm", "m@example.com", "pw-secret").toString().contains("secret"))
        assertFalse(ChangePasswordBody("old-secret", "code-secret", "new-secret").toString().contains("secret"))
        assertFalse(RefreshBody("refresh-secret").toString().contains("secret"))
        assertFalse(CodeBody("code-secret").toString().contains("secret"))
    }

    @Test
    fun shouldReadTheTokensTheServerSendsToABrowserWithoutARefreshToken() = runTest {
        answer = { HttpStatusCode.OK to """{"accessToken":"a","expiresInSeconds":900,"tokenType":"Bearer"}""" }

        val tokens = client().reauthenticate("p")

        assertNull(tokens.refreshToken)
        assertEquals(900, tokens.expiresInSeconds)
    }

    @Test
    fun shouldReadTheAddressAwaitingItsCodeAndWhenItStopsWorking() = runTest {
        answer = {
            HttpStatusCode.OK to
                """{"id":"1","username":"u","email":"old@example.com","emailVerified":true,"passwordSet":true,""" +
                    """"roles":[],"pendingEmail":""" +
                    """{"address":"new@example.com","expiresAt":"2026-10-25T12:30:00Z"}}"""
        }

        val profile = client().profile()

        assertEquals("new@example.com", profile.pendingEmail?.address)
        assertEquals("2026-10-25T12:30:00Z", profile.pendingEmail?.expiresAt)
        assertEquals(Instant.parse("2026-10-25T12:30:00Z"), profile.pendingEmail?.expiry)
        assertEquals("old@example.com", profile.email, "the address in force is not the pending one")
    }

    @Test
    fun shouldTellAnEmaillessAccountFromOneWithAnAddress() = runTest {
        answer = {
            HttpStatusCode.OK to
                """{"id":"1","username":"u","email":null,"emailVerified":false,"passwordSet":false,"roles":[]}"""
        }
        val emailless = client().profile()
        answer = {
            HttpStatusCode.OK to
                """{"id":"1","username":"u","email":"a@example.com","emailVerified":false,"passwordSet":true,""" +
                    """"roles":[]}"""
        }
        val unconfirmed = client().profile()

        assertTrue(emailless.emailless)
        assertFalse(unconfirmed.emailless, "an unconfirmed address is still an address: the owner can confirm it")
    }

    @Test
    fun shouldReadNoPendingAddressWhenTheServerSendsNoneOrNull() = runTest {
        answer = {
            HttpStatusCode.OK to """{"id":"1","username":"u","emailVerified":false,"passwordSet":true,"roles":[]}"""
        }
        val absent = client().profile()
        answer = {
            HttpStatusCode.OK to
                """{"id":"1","username":"u","emailVerified":false,"passwordSet":true,"roles":[],""" +
                    """"pendingEmail":null}"""
        }
        val explicit = client().profile()

        assertNull(absent.pendingEmail)
        assertNull(explicit.pendingEmail)
    }

    @Test
    fun shouldNotFailOnAnExpiryItCannotRead() = runTest {
        answer = {
            HttpStatusCode.OK to
                """{"id":"1","username":"u","emailVerified":false,"passwordSet":true,"roles":[],""" +
                    """"pendingEmail":{"address":"new@example.com","expiresAt":"soon"}}"""
        }

        val profile = client().profile()

        assertEquals("new@example.com", profile.pendingEmail?.address)
        assertNull(profile.pendingEmail?.expiry)
    }

    @Test
    fun shouldReadTheIdentitiesWithKeyDateAndRemovability() = runTest {
        answer = {
            HttpStatusCode.OK to
                """{"providers":[{"provider":"google","key":"google:1","linkedAt":"2026-10-01T09:00:00Z",""" +
                    """"removable":false},{"provider":"github","key":"github:2","linkedAt":"later","removable":true}]}"""
        }

        val providers = client().providers()

        assertEquals(listOf("google", "github"), providers.map { link -> link.provider })
        assertEquals("google:1", providers[0].key)
        assertFalse(providers[0].removable)
        assertEquals(Instant.parse("2026-10-01T09:00:00Z"), providers[0].linkedInstant)
        assertNull(providers[1].linkedInstant, "an unreadable date does not fail the list")
    }

    @Test
    fun shouldReadAnEmptyListWhenNothingIsLinked() = runTest {
        answer = { HttpStatusCode.OK to """{"providers":[]}""" }

        assertEquals(emptyList(), client().providers())
    }

    @Test
    fun shouldPercentEncodeTheProviderSoItCannotAddAPathSegment() = runTest {
        client().removeProvider("a/b?c d")

        assertEquals(listOf("DELETE" to "/auth/account/providers/a%2Fb%3Fc%20d"), sent)
    }

    @Test
    fun shouldRefuseToRemoveABlankProviderWithoutSendingAnything() = runTest {
        assertFailsWith<IllegalArgumentException> { client().removeProvider(" ") }

        assertEquals(emptyList(), sent)
    }

    @Test
    fun shouldClassifyTheRefusalsOfARemoval() = runTest {
        answer = { HttpStatusCode.Conflict to """{"title":"last_sign_in_method","status":409}""" }
        val last = assertFailsWith<KmpClientException> { client().removeProvider("google") }
        answer = { HttpStatusCode.NotFound to """{"title":"provider_not_linked","status":404}""" }
        val absent = assertFailsWith<KmpClientException> { client().removeProvider("gitlab") }

        assertEquals(AccountRefusal.LAST_SIGN_IN_METHOD, last.accountRefusal())
        assertEquals(AccountRefusal.PROVIDER_NOT_LINKED, absent.accountRefusal())
    }

    @Test
    fun shouldClassifyTheRefusalOfAMailDependentCallOnAnEmaillessAccount() = runTest {
        answer = { HttpStatusCode.Conflict to """{"title":"email_required","status":409}""" }

        val refused = assertFailsWith<KmpClientException> { client().requestPasswordChangeCode() }

        assertEquals(AccountRefusal.EMAIL_REQUIRED, refused.accountRefusal())
    }
}
