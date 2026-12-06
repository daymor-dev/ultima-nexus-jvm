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

package dev.daymor.ultimanexus.kmp.shell

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Tests for [RedirectUri]: an address from outside is the registered redirect or it is ignored. */
class RedirectUriTest {

    private val custom = "com.example.tickets:/oauth2redirect"

    private val claimed = "https://app.example.com/oauth2redirect"

    @Test
    fun shouldAcceptTheRegisteredRedirectWithItsResultInTheQuery() {
        assertTrue(RedirectUri.matches("$custom?code=abc&state=xyz", custom))
        assertTrue(RedirectUri.matches("$claimed?code=abc&state=xyz", claimed))
    }

    @Test
    fun shouldCompareSchemeAndHostWithoutCase() {
        assertTrue(RedirectUri.matches("HTTPS://APP.example.com/oauth2redirect?code=1", claimed))
    }

    @Test
    fun shouldRefuseAnotherPathSchemeOrHost() {
        assertFalse(RedirectUri.matches("com.example.tickets:/other", custom))
        assertFalse(RedirectUri.matches("com.example.other:/oauth2redirect", custom))
        assertFalse(RedirectUri.matches("https://evil.example.com/oauth2redirect", claimed))
        assertFalse(RedirectUri.matches("https://app.example.com/oauth2redirect/extra", claimed))
        assertFalse(RedirectUri.matches("https://app.example.com/oauth2redirect2", claimed))
    }

    @Test
    fun shouldRefuseUserInformationFragmentsAndControlCharacters() {
        assertFalse(RedirectUri.matches("https://app.example.com@evil.example.com/oauth2redirect", claimed))
        assertFalse(RedirectUri.matches("https://user:pw@app.example.com/oauth2redirect", claimed))
        assertFalse(RedirectUri.matches("$claimed#code=1", claimed))
        assertFalse(RedirectUri.matches("$claimed?code=1\n", claimed))
        assertFalse(RedirectUri.matches("https://app.example.com\\@evil.example.com/oauth2redirect", claimed))
    }

    @Test
    fun shouldRefuseAnOversizedAddress() {
        assertFalse(RedirectUri.matches("$claimed?code=" + "a".repeat(RedirectUri.MAX_LENGTH), claimed))
    }

    @Test
    fun shouldRefuseAnUnregistrableRegisteredUri() {
        for (bad in listOf("tickets:/cb", "http://app.example.com/cb", "javascript:alert(1)", "", "https:///cb")) {
            assertFalse(RedirectUri.isAcceptable(bad), bad)
            assertFalse(RedirectUri.matches(bad, bad), bad)
        }
        assertTrue(RedirectUri.isAcceptable(custom))
        assertTrue(RedirectUri.isAcceptable(claimed))
    }
}
