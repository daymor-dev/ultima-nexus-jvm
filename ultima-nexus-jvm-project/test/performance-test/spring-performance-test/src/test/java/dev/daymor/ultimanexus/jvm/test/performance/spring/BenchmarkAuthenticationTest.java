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

package dev.daymor.ultimanexus.jvm.test.performance.spring;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how {@link AbstractSpringEndpointBenchmark} authenticates the benchmark of a secured application: the
 * tokens it mints are accepted by the decoder the benchmark registers, outlive any benchmark, and the configuration
 * that registers the decoder is booted with the application.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BenchmarkAuthenticationTest {

    /** The role the probe token carries. */
    private static final String ROLE = "USER";

    /** The tenant claim of a token-resolved tenant. */
    private static final String TENANT_CLAIM = "tenant_id";

    /** The tenant the probe token names. */
    private static final String TENANT = "bench-tenant";

    /** The decoder the registered configuration verifies tokens with. */
    private final JwtDecoder decoder = new SecuredFtTestConfig().jwtDecoder();

    @Test
    void shouldMintTokenTheRegisteredDecoderAcceptsWhenBenchmarkAuthenticates() {

        final String token = AbstractSpringEndpointBenchmark.benchmarkTokens().mintForRoles(ROLE);

        final Jwt jwt = decoder.decode(token);

        assertThat(jwt.getClaimAsStringList("roles")).containsExactly(ROLE);
    }

    @Test
    void shouldSignTenantIntoTokenWhenBenchmarkResolvesTenantFromToken() {

        final String token
            = AbstractSpringEndpointBenchmark.benchmarkTokens().mintWithClaims(Map.of(TENANT_CLAIM, TENANT), ROLE);

        assertThat(decoder.decode(token).getClaimAsString(TENANT_CLAIM)).isEqualTo(TENANT);
    }

    @Test
    void shouldStayValidLongerThanAnyBenchmarkRunsWhenTokenIsMinted() {

        final Jwt jwt = decoder.decode(AbstractSpringEndpointBenchmark.benchmarkTokens().mintForRoles(ROLE));

        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isGreaterThanOrEqualTo(Duration.ofHours(1));
    }

    @Test
    void shouldBootTheApplicationWithTheExtraConfigurationsWhenBenchmarkNamesThem() {

        final Class<?>[] sources = AbstractSpringEndpointBenchmark.bootSources(String.class, SecuredFtTestConfig.class);

        assertThat(sources).containsExactly(String.class, SecuredFtTestConfig.class);
    }

    @Test
    void shouldBootOnlyTheApplicationWhenBenchmarkNamesNoExtraConfiguration() {

        final Class<?>[] sources = AbstractSpringEndpointBenchmark.bootSources(String.class);

        assertThat(sources).containsExactly(String.class);
    }
}
