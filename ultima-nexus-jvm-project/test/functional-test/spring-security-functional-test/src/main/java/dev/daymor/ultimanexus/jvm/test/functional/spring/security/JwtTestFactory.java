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

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Mints signed HS256 JWTs for functional tests of
 * {@code @Secured} endpoints.
 *
 * <p>
 * The factory signs tokens with the same symmetric secret the
 * paired {@link SecuredFtTestConfig} decoder verifies, so a token
 * minted here authenticates against the framework's opt-in security
 * filter chain in tests. Each token carries the requested roles in a
 * {@code roles} claim, which {@link SecuredFtTestConfig}'s converter
 * maps to {@code ROLE_<role>} granted authorities — the form the
 * per-entity {@code hasRole(...)} rules expect.
 * </p>
 *
 * {@snippet :
 * JwtTestFactory factory = new JwtTestFactory(SecuredFtTestConfig.TEST_SECRET);
 * String token = factory.mintForRole("USER");
 * client.get().uri("/authors").header("Authorization", "Bearer " + token).exchange().expectStatus().isOk();
 * }
 *
 * @author Malcolm Rozé
 * @see    SecuredFtTestConfig
 * @since  0.9.0
 */
public final class JwtTestFactory {

    /** Claim name carrying the principal's roles. */
    public static final String ROLES_CLAIM = "roles";

    /** Subject assigned to every minted test token. */
    private static final String TEST_SUBJECT = "ft-test-user";

    /** Token lifetime when none is given — long enough for one test class. */
    private static final Duration DEFAULT_TIME_TO_LIVE = Duration.ofMinutes(10L);

    /** HMAC key algorithm matching the HS256 header. */
    private static final String HMAC_SHA256 = "HmacSHA256";

    /** The Spring Security encoder bound to the shared test secret. */
    private final JwtEncoder encoder;

    /** How long a minted token stays valid. */
    private final Duration timeToLive;

    /**
     * Creates a factory signing tokens with the given symmetric
     * secret.
     *
     * @param secret The shared HMAC secret — must be at least 256
     *               bits (32 bytes) for HS256.
     */
    public JwtTestFactory(final String secret) {

        this(secret, DEFAULT_TIME_TO_LIVE);
    }

    /**
     * Creates a factory signing tokens with the given symmetric secret that stay valid for the given time, for a
     * caller that outlives the default ten minutes, such as a benchmark driving an application for an hour.
     *
     * @param secret     The shared HMAC secret — must be at least 256 bits (32 bytes) for HS256.
     * @param timeToLive How long every minted token stays valid.
     */
    public JwtTestFactory(final String secret, final Duration timeToLive) {

        this.timeToLive = timeToLive;
        final SecretKeySpec key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256);
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    /**
     * Mints a signed HS256 token carrying the given roles.
     *
     * @param  roles The roles to embed in the {@code roles} claim
     *               (without the {@code ROLE_} prefix).
     * @return       A compact-serialised signed JWT.
     */
    public String mintForRoles(final String... roles) {

        return mintForSubject(TEST_SUBJECT, roles);
    }

    /**
     * Mints a signed HS256 token for a named subject carrying the given roles.
     *
     * <p>
     * A row-ownership suite needs two callers holding the same role but owning
     * different rows, which a fixed subject cannot express: with one subject
     * every token resolves to the same owner and a leak between callers is
     * indistinguishable from correct behaviour.
     * </p>
     *
     * @param  subject The {@code sub} claim, which an ownership resolver reads
     *                 as the row's owner.
     * @param  roles   The roles to embed in the {@code roles} claim (without
     *                 the {@code ROLE_} prefix).
     * @return         A compact-serialised signed JWT.
     */
    public String mintForSubject(final String subject, final String... roles) {

        return mint(subject, Map.of(), roles);
    }

    /**
     * Mints a signed HS256 token carrying extra claims, such as the tenant
     * the caller acts for.
     *
     * <p>
     * An application resolving the tenant from a token claim
     * ({@code ultima-nexus.tenancy.resolver = CLAIM}) binds the tenant the
     * token names, so a suite acting for a tenant needs it signed into the
     * token rather than sent in a header.
     * </p>
     *
     * {@snippet :
     *
     * String token = factory.mintWithClaims(Map.of("tenant_id", "acme"), "USER");
     * }
     *
     * @param  claims The extra claims to sign into the token.
     * @param  roles  The roles to embed in the {@code roles} claim (without
     *                the {@code ROLE_} prefix).
     * @return        A compact-serialised signed JWT.
     */
    public String mintWithClaims(final Map<String, Object> claims, final String... roles) {

        return mint(TEST_SUBJECT, claims, roles);
    }

    /**
     * Mints a signed HS256 token for a named subject carrying extra claims.
     *
     * <p>
     * A suite whose rows belong to an owner and to a tenant at once needs both
     * signed into one token: the subject the ownership resolver reads, and the
     * tenant an application resolving it from a claim binds.
     * </p>
     *
     * {@snippet :
     *
     * String token = factory.mintForSubjectWithClaims("owner-1", Map.of("tenant_id", "acme"), "USER");
     * }
     *
     * @param  subject The {@code sub} claim, which an ownership resolver reads
     *                 as the row's owner.
     * @param  claims  The extra claims to sign into the token.
     * @param  roles   The roles to embed in the {@code roles} claim (without
     *                 the {@code ROLE_} prefix).
     * @return         A compact-serialised signed JWT.
     */
    public
        String mintForSubjectWithClaims(final String subject, final Map<String, Object> claims, final String... roles) {

        return mint(subject, claims, roles);
    }

    private String mint(final String subject, final Map<String, Object> extraClaims, final String... roles) {

        final List<String> roleList = Arrays.asList(roles);
        final Instant now = Instant.now();
        final JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
            .subject(subject)
            .claim(ROLES_CLAIM, roleList)
            .issuedAt(now)
            .expiresAt(now.plus(timeToLive));

        extraClaims.forEach(claims::claim);
        final JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    /**
     * Mints a signed HS256 token carrying a single role.
     *
     * @param  role The role to embed (without the {@code ROLE_}
     *              prefix).
     * @return      A compact-serialised signed JWT.
     */
    public String mintForRole(final String role) {

        return mintForRoles(role);
    }
}
