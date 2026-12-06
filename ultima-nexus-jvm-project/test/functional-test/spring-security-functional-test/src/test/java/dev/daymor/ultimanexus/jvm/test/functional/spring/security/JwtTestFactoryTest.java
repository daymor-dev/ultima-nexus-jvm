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

package dev.daymor.ultimanexus.jvm.test.functional.spring.security;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JwtTestFactory}: a token minted with extra claims carries them, signed so the paired test
 * decoder accepts it.
 *
 * @author Malcolm Rozé
 */
class JwtTestFactoryTest {

    /** The tenant claim. */
    private static final String TENANT_CLAIM = "tenant_id";

    /** The tenant the token names. */
    private static final String ACME = "acme";

    /** The subject owning the caller's rows. */
    private static final String OWNER = "owner-1";

    /** The role the token carries. */
    private static final String USER = "USER";

    /** The minutes a token minted without a lifetime stays valid. */
    private static final long DEFAULT_MINUTES = 10L;

    /** The hours a long-running caller asks for. */
    private static final long LONG_HOURS = 6L;

    /** The lifetime of a token minted without one. */
    private static final Duration DEFAULT_LIFETIME = Duration.ofMinutes(DEFAULT_MINUTES);

    /** A lifetime a long-running caller asks for. */
    private static final Duration LONG_LIFETIME = Duration.ofHours(LONG_HOURS);

    /** The decoder the functional tests verify tokens with. */
    private final JwtDecoder decoder = new SecuredFtTestConfig().jwtDecoder();

    @Test
    void shouldSignExtraClaimsIntoToken() {

        final String token
            = new JwtTestFactory(SecuredFtTestConfig.TEST_SECRET).mintWithClaims(Map.of(TENANT_CLAIM, ACME), USER);

        final Jwt jwt = decoder.decode(token);

        assertThat(jwt.getClaimAsString(TENANT_CLAIM)).isEqualTo(ACME);
        assertThat(jwt.getClaimAsStringList(JwtTestFactory.ROLES_CLAIM)).containsExactly(USER);
    }

    @Test
    void shouldSignSubjectAndExtraClaimsIntoTokenWhenSubjectIsNamed() {

        final String token = new JwtTestFactory(SecuredFtTestConfig.TEST_SECRET).mintForSubjectWithClaims(OWNER,
            Map.of(TENANT_CLAIM, ACME), USER);

        final Jwt jwt = decoder.decode(token);

        assertThat(jwt.getSubject()).isEqualTo(OWNER);
        assertThat(jwt.getClaimAsString(TENANT_CLAIM)).isEqualTo(ACME);
        assertThat(jwt.getClaimAsStringList(JwtTestFactory.ROLES_CLAIM)).containsExactly(USER);
    }

    @Test
    void shouldMintNoTenantWhenNoneIsAsked() {

        final Jwt jwt = decoder.decode(new JwtTestFactory(SecuredFtTestConfig.TEST_SECRET).mintForRole(USER));

        assertThat(jwt.hasClaim(TENANT_CLAIM)).isFalse();
    }

    @Test
    void shouldExpireTenMinutesAfterIssueWhenNoLifetimeIsGiven() {

        final String token = new JwtTestFactory(SecuredFtTestConfig.TEST_SECRET).mintForRoles(USER);

        final Jwt jwt = decoder.decode(token);

        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(DEFAULT_LIFETIME);
    }

    @Test
    void shouldExpireAfterTheGivenLifetimeWhenOneIsGiven() {

        final String token = new JwtTestFactory(SecuredFtTestConfig.TEST_SECRET, LONG_LIFETIME).mintForRoles(USER);

        final Jwt jwt = decoder.decode(token);

        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(LONG_LIFETIME);
    }
}
