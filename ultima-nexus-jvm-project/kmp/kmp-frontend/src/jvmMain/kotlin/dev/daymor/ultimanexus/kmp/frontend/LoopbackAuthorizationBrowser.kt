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

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.awt.Desktop
import java.io.IOException
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.URI
import java.nio.charset.StandardCharsets
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * A desktop's way to a provider sign-in: the system browser, and a listener on the loopback interface.
 *
 * What RFC 8252 prescribes for a native app on a desktop. The person signs in in the browser they already use — with
 * its saved passwords and passkeys — rather than in a window this app draws and could read. The result comes back to
 * `http://127.0.0.1:<port><callbackPath>`, on a port the operating system picks for this attempt alone; the server
 * accepts any port there (§7.3), and the PKCE verifier is what makes a code intercepted by another local process
 * useless.
 *
 * The listener is bound to `127.0.0.1` by address, never to `localhost`: §8.3 warns that the name may resolve to
 * something other than the loopback interface. It lives for one attempt and is closed whatever the outcome. Register
 * the client on the server as `http://127.0.0.1<callbackPath>`, without a port.
 *
 * A tab the person simply closes cannot be seen from here, so an attempt that hears nothing within [patience] is
 * reported as dismissed; cancelling the calling coroutine ends it sooner.
 *
 * ```kotlin
 * val browser = LoopbackAuthorizationBrowser(returnPage = { "You can close this tab and return to Notes." })
 * ```
 *
 * @param callbackPath the path the browser is sent back to.
 * @param returnPage the words the tab shows once it has handed the result over, in the language the app is drawn in at
 *   that moment.
 * @param patience how long to wait for the browser to come back.
 * @param open opens an address in the system browser; the default uses `java.awt.Desktop`.
 */
public class LoopbackAuthorizationBrowser(
    private val callbackPath: String = DEFAULT_CALLBACK_PATH,
    private val returnPage: () -> String = { DEFAULT_RETURN_PAGE },
    private val patience: Duration = 5.minutes,
    private val open: (URI) -> Unit = { address -> openInSystemBrowser(address) },
) : AuthorizationBrowser {

    override suspend fun authorize(authorizeUrlFor: (redirectUri: String) -> String): BrowserReturn =
        withContext(Dispatchers.IO) {
            val server = HttpServer.create(InetSocketAddress(Inet4Address.getByAddress(LOOPBACK), 0), 0)
            val redirectUri = "http://${server.address.address.hostAddress}:${server.address.port}$callbackPath"
            val received = CompletableDeferred<String>()

            server.createContext(callbackPath) { exchange -> receive(exchange, redirectUri, received) }
            server.start()

            try {
                open(URI(authorizeUrlFor(redirectUri)))

                withTimeoutOrNull(patience) { received.await() }?.let { BrowserReturn.Redirected(redirectUri, it) }
                    ?: BrowserReturn.Dismissed
            } catch (unopened: IOException) {
                BrowserReturn.Failed("the browser could not be opened: ${unopened.message}")
            } catch (unsupported: UnsupportedOperationException) {
                BrowserReturn.Failed("this desktop cannot open a browser: ${unsupported.message}")
            } finally {
                server.stop(0)
            }
        }

    /** Hands the redirect over, and tells the person in the browser tab that they are done there. */
    private fun receive(exchange: HttpExchange, redirectUri: String, received: CompletableDeferred<String>) {
        exchange.use {
            if (exchange.requestURI.rawPath != callbackPath) {
                exchange.sendResponseHeaders(NOT_FOUND, NO_BODY)
                return
            }
            received.complete("$redirectUri?${exchange.requestURI.rawQuery.orEmpty()}")

            val body = page(returnPage()).toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
            // The address carried a one-time code; nothing about this page should be kept or re-sent.
            exchange.responseHeaders.add("Cache-Control", "no-store")
            exchange.responseHeaders.add("Referrer-Policy", "no-referrer")
            exchange.sendResponseHeaders(OK, body.size.toLong())
            exchange.responseBody.write(body)
        }
    }

    private fun page(words: String): String =
        "<!doctype html><html><head><meta charset=\"utf-8\"></head>" +
            "<body style=\"font-family:sans-serif;margin:4em auto;max-width:32em;text-align:center\">" +
            "<p>${escaped(words)}</p></body></html>"

    private fun escaped(text: String): String = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    public companion object {

        /** The path the browser is sent back to unless another is chosen. */
        public const val DEFAULT_CALLBACK_PATH: String = "/callback"

        /** What the tab shows unless the app supplies its own, translated words. */
        public const val DEFAULT_RETURN_PAGE: String = "You can close this tab and return to the application."

        private val LOOPBACK = byteArrayOf(127, 0, 0, 1)

        private const val OK = 200

        private const val NOT_FOUND = 404

        /** `sendResponseHeaders` reads -1 as "no body". */
        private const val NO_BODY = -1L

        /**
         * Opens an address in the system browser.
         *
         * @param address the address.
         * @throws UnsupportedOperationException when this desktop has no browser to open.
         * @throws IOException when the browser could not be started.
         */
        public fun openInSystemBrowser(address: URI) {
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                throw UnsupportedOperationException("java.awt.Desktop cannot browse on this system")
            }
            Desktop.getDesktop().browse(address)
        }
    }
}
