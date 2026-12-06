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

package dev.daymor.ultimanexus.jvm.configuration.spring.tenancy;

import java.util.Map;

import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * The bearer tokens the claim-resolution chain tests authenticate with, decoded the way a resource server's
 * decoder hands them to Spring Security.
 *
 * @author Malcolm Rozé
 */
final class BearerTokens {

    /** The token naming the tenant {@link #ACME}. */
    static final String ACME_TOKEN = "acme-token";

    /** The token naming no tenant. */
    static final String UNSCOPED_TOKEN = "unscoped-token";

    /** The tenant {@link #ACME_TOKEN} names. */
    static final String ACME = "acme";

    /** The tokens the decoders accept, by value. */
    private static final Map<String, Jwt> TOKENS = Map.of(ACME_TOKEN, jwt(ACME_TOKEN, Map.of("tenant_id", ACME)),
        UNSCOPED_TOKEN, jwt(UNSCOPED_TOKEN, Map.of("scope", "read")));

    private BearerTokens() {

        // Not instantiable
    }

    /**
     * Decodes a token the way a resource server's decoder does: a known value yields its validated claims.
     *
     * @param  token the bearer token's value.
     * @return       the decoded token.
     */
    static Jwt decode(final String token) {

        final Jwt jwt = TOKENS.get(token);

        if (jwt == null) {

            throw new BadJwtException("unknown token");
        }
        return jwt;
    }

    private static Jwt jwt(final String token, final Map<String, Object> claims) {

        return Jwt.withTokenValue(token)
            .header("alg", "none")
            .subject("alice")
            .claims(all -> all.putAll(claims))
            .build();
    }
}
