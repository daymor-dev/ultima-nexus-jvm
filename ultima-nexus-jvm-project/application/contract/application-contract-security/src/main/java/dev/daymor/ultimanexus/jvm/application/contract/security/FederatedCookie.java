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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A cookie the redemption response sets beside the credential it answers with.
 *
 * <p>
 * A browser client that redeems a provider sign-in receives its tokens in the response body, where script can
 * read them. Some credentials must reach the browser where script cannot — an {@code HttpOnly} cookie a media
 * element presents on its own requests, say. The hook that issues the credential attaches such cookies to it,
 * and the broker writes each one as a {@code Set-Cookie} header on the token response.
 * </p>
 *
 * <p>
 * The attributes follow RFC 6265bis. Every such cookie is {@code Secure}: it carries a credential, and a
 * browser accepts a {@code Secure} cookie from {@code http://localhost}, which it treats as a secure context,
 * so development needs no weaker variant. {@link #of(String, String, Duration)} starts from the strict end for
 * the rest too — {@code HttpOnly}, {@code SameSite=Strict}, path {@code /} — so a cookie is only as exposed as
 * its issuer makes it.
 * </p>
 *
 * {@snippet :
 *
 * FederatedCookie audio
 *     = FederatedCookie.of("sample_access", pair.accessToken(), Duration.ofMinutes(15)).withPath("/api/tracks");
 * }
 *
 * @param  name     The cookie's name, an RFC 6265 token.
 * @param  value    The cookie's value, cookie-octets only; empty to clear it.
 * @param  maxAge   How long the browser keeps it — zero clears it — or {@code null} for a session cookie.
 * @param  path     The path it is sent under, starting with {@code /}.
 * @param  domain   The domain it is sent to, or {@code null} for the responding host only.
 * @param  httpOnly Whether script is denied access to it.
 * @param  sameSite Which cross-site requests carry it.
 * @author          Malcolm Rozé
 * @see             FederatedCredential#withCookie(FederatedCookie)
 * @since           0.9.0
 */
public record FederatedCookie(
    String name, String value, @Nullable Duration maxAge, String path, @Nullable String domain, boolean httpOnly,
    SameSite sameSite) {

    /** The prefix of a cookie bound to the exact host, over a secure connection, for the whole site. */
    private static final String HOST_PREFIX = "__Host-";

    /** How an error message names the cookie it is about. */
    private static final String COOKIE = "Cookie '";

    /** The RFC 7230 separators, which a token may not contain. */
    private static final String SEPARATORS = "()<>@,;:\\\"/[]?={} \t";

    /** The highest character of US-ASCII. */
    private static final char ASCII_MAX = 0x7E;

    /** The highest control character. */
    private static final char CONTROL_MAX = 0x20;

    /**
     * Which cross-site requests carry a cookie (RFC 6265bis §4.1.2.7).
     */
    public enum SameSite {

        /** Only same-site requests. */
        STRICT,

        /** Same-site requests and top-level cross-site navigations. */
        LAX,

        /** Every request. */
        NONE;

        /**
         * The attribute's value as the header spells it.
         *
         * @return {@code Strict}, {@code Lax} or {@code None}.
         */
        public String attributeValue() {

            final String lower = name().toLowerCase(Locale.ROOT);

            return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
        }
    }

    /**
     * Canonical constructor validating the cookie.
     *
     * @param  name                     The name.
     * @param  value                    The value.
     * @param  maxAge                   The lifetime, or {@code null}.
     * @param  path                     The path.
     * @param  domain                   The domain, or {@code null}.
     * @param  httpOnly                 Whether script is denied access.
     * @param  sameSite                 The cross-site policy.
     * @throws IllegalArgumentException When a name, value, path or domain is malformed, the lifetime is
     *                                  negative, or a {@code __Host-} name has a path other than {@code /}
     *                                  or a domain.
     */
    public FederatedCookie {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(sameSite, "sameSite");

        if (!isToken(name)) {

            throw new IllegalArgumentException("A cookie name must be a non-empty token: '" + name + "'.");
        }

        if (!isCookieValue(value)) {

            throw new IllegalArgumentException("The value of cookie '"
                + name
                + "' holds a character a cookie "
                + "value may not: whitespace, a double quote, a comma, a semicolon or a backslash.");
        }

        if (maxAge != null && maxAge.isNegative()) {

            throw new IllegalArgumentException("The lifetime of cookie '" + name + "' may not be negative.");
        }

        if (!path.startsWith("/") || path.indexOf(';') >= 0 || containsControl(path)) {

            throw new IllegalArgumentException(
                "The path of cookie '" + name + "' must start with '/' and hold no ';' or control character.");
        }

        if (domain != null && !isHostName(domain)) {

            throw new IllegalArgumentException("The domain of cookie '" + name + "' is not a host name.");
        }

        if (name.startsWith(HOST_PREFIX) && !("/".equals(path) && domain == null)) {

            throw new IllegalArgumentException(
                COOKIE + name + "' has the __Host- prefix, which requires path '/' " + "and no domain.");
        }
    }

    /**
     * A cookie at its strictest: {@code HttpOnly}, {@code SameSite=Strict}, for the whole site of the
     * responding host.
     *
     * @param  name   The name.
     * @param  value  The value.
     * @param  maxAge How long the browser keeps it, or {@code null} for a session cookie.
     * @return        The cookie.
     */
    public static FederatedCookie of(final String name, final String value, final @Nullable Duration maxAge) {

        return new FederatedCookie(name, value, maxAge, "/", null, true, SameSite.STRICT);
    }

    /**
     * This cookie, sent under another path.
     *
     * @param  newPath The path, starting with {@code /}.
     * @return         The cookie.
     */
    public FederatedCookie withPath(final String newPath) {

        return new FederatedCookie(name, value, maxAge, newPath, domain, httpOnly, sameSite);
    }

    /**
     * This cookie, sent to a domain and its subdomains rather than the responding host alone.
     *
     * @param  newDomain The domain.
     * @return           The cookie.
     */
    public FederatedCookie withDomain(final String newDomain) {

        return new FederatedCookie(name, value, maxAge, path, newDomain, httpOnly, sameSite);
    }

    /**
     * This cookie, under another cross-site policy.
     *
     * @param  newSameSite The policy.
     * @return             The cookie.
     */
    public FederatedCookie withSameSite(final SameSite newSameSite) {

        return new FederatedCookie(name, value, maxAge, path, domain, httpOnly, newSameSite);
    }

    /**
     * Whether another cookie would replace this one in a browser's store: the same name, path and domain.
     *
     * @param  other The other cookie.
     * @return       {@code true} when the two address one stored cookie.
     */
    public boolean addressesSameAs(final FederatedCookie other) {

        return name.equals(other.name) && path.equals(other.path) && Objects.equals(domain, other.domain);
    }

    private static boolean isToken(final String text) {

        if (text.isEmpty()) {

            return false;
        }

        for (int index = 0; index < text.length(); index++) {

            final char character = text.charAt(index);

            if (character <= CONTROL_MAX || character > ASCII_MAX || SEPARATORS.indexOf(character) >= 0) {

                return false;
            }
        }

        return true;
    }

    private static boolean isHostName(final String text) {

        if (text.isEmpty() || text.startsWith(".") || text.endsWith(".") || text.contains("..")) {

            return false;
        }

        for (int index = 0; index < text.length(); index++) {

            if (!isHostNameCharacter(text.charAt(index))) {

                return false;
            }
        }

        return true;
    }

    private static boolean isHostNameCharacter(final char character) {

        return character <= ASCII_MAX && (character == '.' || character == '-' || Character.isLetterOrDigit(character));
    }

    private static boolean isCookieValue(final String text) {

        for (int index = 0; index < text.length(); index++) {

            final char character = text.charAt(index);

            if (character <= CONTROL_MAX || character > ASCII_MAX || "\",;\\".indexOf(character) >= 0) {

                return false;
            }
        }

        return true;
    }

    private static boolean containsControl(final String text) {

        for (int index = 0; index < text.length(); index++) {

            if (text.charAt(index) < CONTROL_MAX) {

                return true;
            }
        }

        return false;
    }
}
