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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account;

import java.time.Instant;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.account.ProviderLink;

/**
 * The JSON answers of the routes that issue tokens.
 *
 * <p>
 * A browser's answer has no refresh token component at all, not a null one: the refresh token reaches a browser
 * only as an {@code HttpOnly} cookie that its scripts cannot read.
 * </p>
 *
 * {@snippet :
 *
 * Object body = AccountResponses.of(pair, Carrier.BROWSER_COOKIE);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AccountResponses {

    /** The token type of every access token. */
    public static final String BEARER = "Bearer";

    private AccountResponses() {

        // Not instantiable
    }

    /**
     * The answer for a caller.
     *
     * @param  pair    the issued pair.
     * @param  carrier how the caller keeps its tokens.
     * @return         a {@link NativeTokens} for a native client, a {@link BrowserTokens} for a browser.
     */
    public static Object of(final TokenResponse pair, final Carrier carrier) {

        if (carrier == Carrier.BROWSER_COOKIE) {

            return new BrowserTokens(pair.accessToken(), pair.expiresInSeconds(), BEARER);
        }
        return new NativeTokens(pair.accessToken(), pair.refreshToken(), pair.expiresInSeconds(), BEARER);
    }

    /**
     * The answer to the list of providers.
     *
     * @param  links the providers of the account.
     * @return       the document.
     */
    public static Providers providers(final List<ProviderLink> links) {

        return new Providers(links.stream()
            .map(link -> new Provider(link.provider(), link.key(), link.linkedAt(), link.removable()))
            .toList());
    }

    /**
     * The providers an account signs in with.
     *
     * @param providers one entry per linked identity, oldest first.
     */
    public record Providers(List<Provider> providers) {

        /**
         * Canonical constructor copying the list.
         *
         * @param providers the entries.
         */
        public Providers {

            providers = List.copyOf(providers);
        }
    }

    /**
     * One provider an account signs in with.
     *
     * @param provider  the provider's name.
     * @param key       the identity's key, the provider and the provider's subject.
     * @param linkedAt  when the identity was linked.
     * @param removable whether removing the provider now leaves the account another way to sign in.
     */
    public record Provider(String provider, String key, Instant linkedAt, boolean removable) {}

    /**
     * What a native client receives.
     *
     * @param accessToken      the access token.
     * @param refreshToken     the refresh token.
     * @param expiresInSeconds how long the access token lives.
     * @param tokenType        always {@code Bearer}.
     */
    public record NativeTokens(String accessToken, String refreshToken, long expiresInSeconds, String tokenType) {

        @Override
        public String toString() {

            return "NativeTokens[expiresInSeconds=" + expiresInSeconds + "]";
        }
    }

    /**
     * What a browser receives.
     *
     * @param accessToken      the access token.
     * @param expiresInSeconds how long it lives.
     * @param tokenType        always {@code Bearer}.
     */
    public record BrowserTokens(String accessToken, long expiresInSeconds, String tokenType) {

        @Override
        public String toString() {

            return "BrowserTokens[expiresInSeconds=" + expiresInSeconds + "]";
        }
    }

    /**
     * What a fresh authentication answers: a new access token only.
     *
     * @param accessToken      the access token whose {@code auth_time} is now.
     * @param expiresInSeconds how long it lives.
     * @param tokenType        always {@code Bearer}.
     */
    public record Reauthenticated(String accessToken, long expiresInSeconds, String tokenType) {

        @Override
        public String toString() {

            return "Reauthenticated[expiresInSeconds=" + expiresInSeconds + "]";
        }
    }
}
