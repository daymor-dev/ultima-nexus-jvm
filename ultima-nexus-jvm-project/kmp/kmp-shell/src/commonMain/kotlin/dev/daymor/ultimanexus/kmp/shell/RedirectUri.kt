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

/**
 * Decides whether an address that reached the app from outside is the redirect it registered.
 *
 * A redirect is the one place a shell accepts input from outside the process: any app or web page can start an activity
 * or open a link with a crafted address. So the comparison is exact, never a prefix or a pattern: scheme, authority and
 * path must equal the registered URI's, the address must stay within [MAX_LENGTH], carry no user information and no
 * fragment, and a private-use scheme must be in reverse-domain form (RFC 8252 section 7.1), because a scheme without a
 * dot is one any other app can plausibly claim. The query is not compared: it carries the result.
 *
 * ```kotlin
 * val registered = "com.example.tickets:/oauth2redirect"
 *
 * RedirectUri.matches("com.example.tickets:/oauth2redirect?code=abc&state=xyz", registered) // true
 * RedirectUri.matches("com.example.tickets:/other", registered) // false
 * ```
 */
public object RedirectUri {

    /** The longest address accepted, far above any real redirect and far below what a crafted one could use. */
    public const val MAX_LENGTH: Int = 2048

    /**
     * Whether [candidate] is the [registered] redirect.
     *
     * @param candidate the address that arrived.
     * @param registered the redirect URI registered for this app's client; it must itself be acceptable.
     * @return `true` only for an exact match of scheme, authority and path.
     */
    public fun matches(candidate: String, registered: String): Boolean {
        val wanted = parse(registered) ?: return false
        val got = parse(candidate) ?: return false

        return got.scheme == wanted.scheme && got.authority == wanted.authority && got.path == wanted.path
    }

    /**
     * Whether [registered] can be a redirect URI of this app at all: an `https` link, or a reverse-domain private-use
     * scheme, with a path and no user information or fragment.
     *
     * @param registered the address to check.
     * @return `true` when it can be registered.
     */
    public fun isAcceptable(registered: String): Boolean = parse(registered) != null

    private fun parse(address: String): Parts? {
        if (address.isEmpty() || address.length > MAX_LENGTH || address.any { it.isISOControl() || it == '\\' }) {
            return null
        }
        if (address.contains('#')) {
            return null
        }
        val colon = address.indexOf(':')

        if (colon <= 0) {
            return null
        }
        val scheme = address.substring(0, colon).lowercase()
        val rest = address.substring(colon + 1)
        val hasAuthority = rest.startsWith("//")
        val afterAuthority = if (hasAuthority) rest.substring(2) else rest
        val pathStart =
            afterAuthority.indexOfFirst { it == '/' || it == '?' }.let { if (it < 0) afterAuthority.length else it }
        val authority = if (hasAuthority) afterAuthority.substring(0, pathStart).lowercase() else ""
        val tail = if (hasAuthority) afterAuthority.substring(pathStart) else rest
        val path = tail.substringBefore('?')

        return Parts(scheme, authority, path).takeIf { allowed(it, hasAuthority) }
    }

    private fun allowed(parts: Parts, hasAuthority: Boolean): Boolean {
        if (parts.authority.contains('@') || !parts.path.startsWith("/") && parts.path.isNotEmpty()) {
            return false
        }
        return when (parts.scheme) {
            HTTPS -> hasAuthority && parts.authority.isNotEmpty() && parts.path.length > 1
            "http",
            "javascript",
            "data",
            "file",
            "content",
            "intent" -> false
            else -> parts.scheme.contains('.') && parts.path.length > 1 && (!hasAuthority || parts.authority.isEmpty())
        }
    }

    private const val HTTPS = "https"

    private data class Parts(val scheme: String, val authority: String, val path: String)
}
