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

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.test.runTest

/**
 * Tests for [LoopbackAuthorizationBrowser], with the system browser replaced by a function that does what the provider
 * would: send the browser to the redirect URI it was given.
 */
class LoopbackAuthorizationBrowserTest {

    private companion object {

        const val RESULT = "code=abc&state=xyz"
    }

    /** Plays the provider: requests the address it was handed, as the browser would after sign-in. */
    private val providerRedirecting: (URI) -> Unit = { address ->
        thread {
            val connection = address.toURL().openConnection() as HttpURLConnection
            connection.inputStream.use { it.readBytes() }
            connection.disconnect()
        }
    }

    @Test
    fun shouldListenOnLoopbackAddressRatherThanName() = runTest {
        var redirectUri = ""
        val browser = LoopbackAuthorizationBrowser(open = providerRedirecting)

        browser.authorize { uri ->
            redirectUri = uri
            "$uri?$RESULT"
        }

        assertTrue(redirectUri.startsWith("http://127.0.0.1:") && redirectUri.endsWith("/callback"))
    }

    @Test
    fun shouldBringBackTheAddressTheBrowserWasSentTo() = runTest {
        val browser = LoopbackAuthorizationBrowser(open = providerRedirecting)

        val returned = browser.authorize { uri -> "$uri?$RESULT" }

        val redirected = assertIs<BrowserReturn.Redirected>(returned)
        assertEquals("${redirected.redirectUri}?$RESULT", redirected.url)
    }

    @Test
    fun shouldReportDismissedWhenBrowserNeverComesBack() = runTest {
        val browser = LoopbackAuthorizationBrowser(patience = 50.milliseconds, open = {})

        assertIs<BrowserReturn.Dismissed>(browser.authorize { uri -> uri })
    }

    @Test
    fun shouldReportFailedWhenBrowserCannotBeOpened() = runTest {
        val browser = LoopbackAuthorizationBrowser(open = { throw IOException("no browser") })

        assertIs<BrowserReturn.Failed>(browser.authorize { uri -> uri })
    }
}
