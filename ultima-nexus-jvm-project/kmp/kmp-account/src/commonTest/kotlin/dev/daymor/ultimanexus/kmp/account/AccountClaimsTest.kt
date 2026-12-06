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

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Tests that the claims of the access token are read for display and that nothing malformed is trusted. */
class AccountClaimsTest {

    private val full =
        jwt(
            mapOf(
                "sub" to "\"3f1c\"",
                "preferred_username" to "\"malcolm\"",
                "roles" to "[\"USER\",\"ADMIN\"]",
                "sid" to "\"family-9\"",
                "ver" to "4",
                "auth_time" to "1000",
                "iat" to "1100",
                "exp" to "2000",
            )
        )

    @Test
    fun shouldReadEveryClaimTheServerIssues() {
        val claims = assertNotNull(AccountClaims.parse(full))

        assertEquals("3f1c", claims.accountId)
        assertEquals("malcolm", claims.username)
        assertEquals(setOf("USER", "ADMIN"), claims.roles)
        assertEquals("family-9", claims.sessionId)
        assertEquals(4L, claims.tokenVersion)
        assertEquals(Instant.fromEpochSeconds(1000), claims.authenticatedAt)
        assertEquals(Instant.fromEpochSeconds(1100), claims.issuedAt)
        assertEquals(Instant.fromEpochSeconds(2000), claims.expiresAt)
    }

    @Test
    fun shouldTakeTheSubjectAsTheAccountNotTheUsername() {
        val claims =
            assertNotNull(AccountClaims.parse(jwt(mapOf("sub" to "\"id-1\"", "preferred_username" to "\"x\""))))

        assertEquals("id-1", claims.accountId)
    }

    @Test
    fun shouldAnswerRolesQuestions() {
        val claims = assertNotNull(AccountClaims.parse(full))

        assertTrue(claims.hasRole("ADMIN"))
        assertFalse(claims.hasRole("admin"), "roles are compared as the server spells them")
    }

    @Test
    fun shouldJudgeHowRecentTheSignInIs() {
        val clock = FixedClock(Instant.fromEpochSeconds(1000 + 4 * 60))
        val claims = assertNotNull(AccountClaims.parse(full))

        assertTrue(claims.authenticatedWithin(5.minutes, clock))

        clock.instant = Instant.fromEpochSeconds(1000 + 6 * 60)

        assertFalse(claims.authenticatedWithin(5.minutes, clock))
    }

    @Test
    fun shouldTreatATokenWithoutAuthenticationTimeAsNotRecent() {
        val claims = assertNotNull(AccountClaims.parse(jwt(mapOf("sub" to "\"x\""))))

        assertFalse(claims.authenticatedWithin(5.minutes))
    }

    @Test
    fun shouldRefuseWhatIsNotACompactJwt() {
        assertNull(AccountClaims.parse(""))
        assertNull(AccountClaims.parse("only.two"))
        assertNull(AccountClaims.parse("a.b.c.d"))
        assertNull(AccountClaims.parse("a.!!!.c"))
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun withPayload(json: String): String =
        "h." + Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(json.encodeToByteArray()) + ".s"

    @Test
    fun shouldRefuseAPayloadThatIsNotAnObjectWithASubject() {
        assertNull(AccountClaims.parse(withPayload("[1,2]")))
        assertNull(AccountClaims.parse(withPayload("not json")))
        assertNull(AccountClaims.parse(withPayload("""{"preferred_username":"x"}""")))
        assertNull(AccountClaims.parse(withPayload("""{"sub":"  "}""")))
    }

    @Test
    fun shouldRefuseATokenLongerThanTheServerEverIssues() {
        val padding = "x".repeat(AccountClaims.MAX_TOKEN_LENGTH)

        assertNull(AccountClaims.parse(full + padding))
    }

    @Test
    fun shouldIgnoreATimeThatIsNotADate() {
        val claims = assertNotNull(AccountClaims.parse(jwt(mapOf("sub" to "\"x\"", "exp" to "9999999999999999"))))

        assertNull(claims.expiresAt)
    }

    @Test
    fun shouldIgnoreClaimsOfTheWrongShape() {
        val claims =
            assertNotNull(
                AccountClaims.parse(withPayload("""{"sub":"x","roles":"ADMIN","ver":"one","auth_time":"soon"}"""))
            )

        assertEquals(emptySet(), claims.roles)
        assertNull(claims.tokenVersion)
        assertNull(claims.authenticatedAt)
    }
}

/** A clock a test moves by hand. */
internal class FixedClock(var instant: Instant) : Clock {

    override fun now(): Instant = instant
}
