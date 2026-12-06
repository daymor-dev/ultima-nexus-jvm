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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Spring-binding wrapper for the framework's
 * {@code SecurityFilterChain} hardening defaults.
 *
 * <p>
 * Bound from {@code ultima-nexus.security.filter-chain.*} application
 * properties. The auto-configuration is on by default, so a chain
 * arrives with the module; {@link #enabled()} set to {@code false}
 * makes it back off, as does an application-supplied chain.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.security.filter-chain.enabled                = true
 * ultima-nexus.security.filter-chain.csrf                   = AUTO
 * ultima-nexus.security.filter-chain.frame-options          = DENY
 * ultima-nexus.security.filter-chain.content-security-policy = "default-src 'self'"
 * ultima-nexus.security.filter-chain.permit-unmatched-exchanges = false
 * ultima-nexus.security.filter-chain.hsts.enabled           = true
 * ultima-nexus.security.filter-chain.hsts.max-age-seconds   = 31536000
 * ultima-nexus.security.filter-chain.hsts.include-subdomains = true
 * ultima-nexus.security.filter-chain.hsts.preload           = false
 * ultima-nexus.security.filter-chain.jwt.bearer-token-cookie   = access_token
 * }
 *
 * @param  enabled                  Master toggle. Default
 *                                  {@code true}; {@code false} makes
 *                                  the auto-config back off entirely.
 * @param  csrf                     Cross-site request forgery policy.
 *                                  Default {@link CsrfPolicy#AUTO}:
 *                                  protected whenever the chain keeps a
 *                                  session, which an interactive sign-in
 *                                  makes it do. Requests presenting an
 *                                  {@code Authorization} header are never
 *                                  subject to it.
 * @param  frameOptions             {@code X-Frame-Options} header
 *                                  policy. Default
 *                                  {@link FrameOptionsPolicy#DENY} —
 *                                  click-jacking defence; opt out per
 *                                  endpoint if a same-origin admin UI
 *                                  needs iframing.
 * @param  contentSecurityPolicy    Value emitted as the
 *                                  {@code Content-Security-Policy}
 *                                  header. Default
 *                                  {@code "default-src 'self'"}.
 *                                  Empty / {@code null} disables the
 *                                  header.
 * @param  permitUnmatchedExchanges Whether a route no rule matched is
 *                                  reachable without authentication.
 *                                  Defaults to {@code false}: a chain that
 *                                  is switched on denies what it was not
 *                                  told about, so adding the first
 *                                  {@code @Secured} entity cannot be what
 *                                  closes an application that was open
 *                                  until then. Set it to {@code true} only
 *                                  for a deliberately public surface.
 * @param  hsts                     HTTP Strict Transport Security
 *                                  configuration. Defaults to one
 *                                  year, subdomains included, no
 *                                  preload.
 * @param  jwt                      How tokens are validated: the claim
 *                                  carrying the principal's roles, the
 *                                  signing secret, and where a bearer token
 *                                  may be read from.
 * @author                          Malcolm Rozé
 * @since                           0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.security.filter-chain")
public record SecurityFilterChainProperties(
    @DefaultValue("true") boolean enabled, @Nullable CsrfPolicy csrf, @Nullable FrameOptionsPolicy frameOptions,
    @Nullable String contentSecurityPolicy, @Nullable HstsProperties hsts, @Nullable JwtProperties jwt,
    boolean permitUnmatchedExchanges) {

    /** Default {@code Content-Security-Policy} value. */
    public static final String DEFAULT_CSP = "default-src 'self'";

    /** Default JWT claim name carrying the principal's roles. */
    public static final String DEFAULT_ROLES_CLAIM = "roles";

    /**
     * Compact constructor applying defaults when fields are absent
     * from the properties source.
     */
    public SecurityFilterChainProperties {

        if (csrf == null) {

            csrf = CsrfPolicy.AUTO;
        }

        if (frameOptions == null) {

            frameOptions = FrameOptionsPolicy.DENY;
        }

        if (contentSecurityPolicy == null) {

            contentSecurityPolicy = DEFAULT_CSP;
        }

        if (hsts == null) {

            hsts = new HstsProperties(true, 0L, true, false);
        }

        if (jwt == null) {

            jwt = new JwtProperties(null, null, null);
        }
    }

    /**
     * How JSON Web Tokens are validated.
     *
     * @param rolesClaim        Name of the claim carrying the principal's roles,
     *                          mapped to {@code ROLE_<role>} granted authorities
     *                          by the framework's default
     *                          {@code JwtAuthenticationConverter}. Default
     *                          {@code "roles"}. Only used when a decoder bean is
     *                          present and the chain wires resource-server
     *                          validation.
     * @param signingSecret     Shared secret used to sign and verify HS256
     *                          tokens. Setting it registers a matched
     *                          {@code JwtEncoder} / {@code JwtDecoder} pair, so a
     *                          self-hosted application that issues its own tokens
     *                          needs no JOSE wiring of its own. Unset by default:
     *                          the framework never invents a signing key, because
     *                          a generated-at-startup secret would invalidate
     *                          every issued token on restart and differ across
     *                          instances. Must be at least 32 bytes.
     * @param bearerTokenCookie Name of a cookie the resource server additionally
     *                          accepts as a bearer-token source, alongside the
     *                          {@code Authorization} header, which keeps working
     *                          unchanged and is always tried first. Unset by
     *                          default, because a cookie is only sound when one
     *                          origin serves both the client and the API: the
     *                          browser attaches it to requests the application
     *                          never issues itself. Set it for a same-origin
     *                          browser client whose media elements and downloads
     *                          cannot carry a header, and issue the cookie
     *                          {@code HttpOnly; Secure; SameSite=Strict} so it is
     *                          unreadable by same-origin scripting and withheld
     *                          from cross-site requests.
     */
    public record JwtProperties(
        @Nullable String rolesClaim, @Nullable String signingSecret, @Nullable String bearerTokenCookie) {

        /** Compact constructor defaulting an absent roles claim. */
        public JwtProperties {

            if (rolesClaim == null || rolesClaim.isBlank()) {

                rolesClaim = DEFAULT_ROLES_CLAIM;
            }
        }
    }

    /**
     * Cross-site request forgery policy.
     *
     * <p>
     * Whatever the policy, a request presenting an {@code Authorization}
     * header is never asked for the anti-forgery token: no browser attaches
     * that header to a request another site caused.
     * </p>
     */
    public enum CsrfPolicy {

        /**
         * Protect state-changing requests whenever the chain keeps a session
         * — that is, whenever an interactive sign-in is configured — and not
         * otherwise, since a chain holding no ambient credential offers
         * nothing to forge.
         */
        AUTO,
        /**
         * Always protect state-changing requests that carry no
         * {@code Authorization} header — for an application adding its own
         * session-based sign-in through a customizer.
         */
        ENABLED,
        /**
         * Never protect. Sound only for an application certain it holds no
         * credential a browser attaches on its own.
         */
        DISABLED
    }

    /** {@code X-Frame-Options} policy. */
    public enum FrameOptionsPolicy {

        /** Disable the header entirely. */
        DISABLED,
        /** {@code SAMEORIGIN} — allow same-origin iframing. */
        SAMEORIGIN,
        /** {@code DENY} — refuse all iframing. */
        DENY
    }

    /**
     * Nested HSTS configuration.
     *
     * @param enabled           Emit the
     *                          {@code Strict-Transport-Security}
     *                          header. Default {@code true}.
     * @param maxAgeSeconds     Max-age in seconds. Zero or negative
     *                          falls back to one year.
     * @param includeSubdomains Emit the {@code includeSubDomains}
     *                          directive. Default {@code true}.
     * @param preload           Emit the {@code preload} directive.
     *                          Default {@code false} — preload list
     *                          submission is an explicit operational
     *                          decision.
     */
    // The defaults sit on the components, not only in the enclosing record's fallback: that fallback applies
    // when the whole block is absent, and setting any single hsts.* key would otherwise bind the others as
    // false, silently switching the header off.
    public record HstsProperties(
        @DefaultValue("true") boolean enabled, long maxAgeSeconds, @DefaultValue("true") boolean includeSubdomains,
        boolean preload) {

        /**
         * One year in seconds — the
         * {@code hstspreload.org} minimum.
         */
        public static final long DEFAULT_MAX_AGE_SECONDS = 31_536_000L;

        /** Threshold for "absent" max-age values. */
        private static final long ABSENT_MAX_AGE = 0L;

        /**
         * Compact constructor applying the one-year default when
         * {@code maxAgeSeconds} is absent (zero or negative).
         */
        public HstsProperties {

            if (maxAgeSeconds <= ABSENT_MAX_AGE) {

                maxAgeSeconds = DEFAULT_MAX_AGE_SECONDS;
            }
        }
    }
}
