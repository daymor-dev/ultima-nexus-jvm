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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.util.Objects;

/**
 * The pair of tokens a client holds after signing in or refreshing.
 *
 * <p>
 * Neither token appears in {@link #toString()}.
 * </p>
 *
 * {@snippet :
 *
 * TokenResponse pair = new TokenResponse(accessToken, refreshToken, 900);
 * }
 *
 * @param  accessToken      the short-lived signed token the API accepts.
 * @param  refreshToken     the opaque token that buys a new pair, once.
 * @param  expiresInSeconds how long the access token stays valid.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record TokenResponse(String accessToken, String refreshToken, long expiresInSeconds) {

    /**
     * Canonical constructor enforcing the required tokens.
     *
     * @param accessToken      the access token.
     * @param refreshToken     the refresh token.
     * @param expiresInSeconds how long the access token stays valid.
     */
    public TokenResponse {

        Objects.requireNonNull(accessToken, "accessToken");
        Objects.requireNonNull(refreshToken, "refreshToken");
    }

    @Override
    public String toString() {

        return "TokenResponse[expiresInSeconds=" + expiresInSeconds + "]";
    }
}
