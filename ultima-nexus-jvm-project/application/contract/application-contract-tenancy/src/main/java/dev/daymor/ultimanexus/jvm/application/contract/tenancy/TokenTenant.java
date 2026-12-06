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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The tenant of a request whose tenant is taken from the caller's validated token.
 *
 * <p>
 * Under claim resolution the token is the only source the tenant is trusted from: the identity provider signed
 * it, the caller cannot change it. The rule, the same on every web stack:
 * </p>
 * <ul>
 * <li>nobody authenticated — no tenant is bound ({@link #ANONYMOUS}); the security chain already decided the
 * request may run anonymously, and a store confining rows by tenant refuses it rather than widening the read;</li>
 * <li>an authenticated caller whose token names no single tenant in the claim is refused
 * ({@value #TENANT_CLAIM_REQUIRED}): a token without a tenant is not a token for any tenant, and a header naming
 * one is never taken in its place;</li>
 * <li>a tenant header that disagrees with the token is refused ({@value #TENANT_MISMATCH}): the caller asked for
 * another tenant's data, and serving its own instead would hide that;</li>
 * <li>otherwise the token's tenant is bound ({@link Bound}).</li>
 * </ul>
 *
 * <p>
 * A claim names a tenant when it is non-blank text or a number; a list or an object names none.
 * </p>
 *
 * {@snippet :
 *
 * switch (TokenTenant.resolve(principalClaims, "tenant_id", request.getHeader("X-Tenant-Id"))) {
 *
 *     case TokenTenant.Bound bound -> tenantContext.set(bound.tenant());
 *     case TokenTenant.Anonymous anonymous -> chain.doFilter(request, response);
 *     case TokenTenant.Refused refused -> response.sendError(TokenTenant.Refused.STATUS);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantContext
 * @since  0.9.0
 */
public sealed interface TokenTenant permits TokenTenant.Bound, TokenTenant.Anonymous, TokenTenant.Refused {

    /** The code of the refusal of a caller whose token names no tenant. */
    String TENANT_CLAIM_REQUIRED = "tenant_claim_required";

    /** The code of the refusal of a tenant header that disagrees with the token. */
    String TENANT_MISMATCH = "tenant_mismatch";

    /** The outcome for a request nobody authenticated. */
    Anonymous ANONYMOUS = new Anonymous();

    /**
     * Resolves the tenant of a request from the authenticated caller's claims.
     *
     * {@snippet :
     *
     * TokenTenant tenant = TokenTenant.resolve(Map.of("tenant_id", "acme"), "tenant_id", null);
     * }
     *
     * @param  claims        the authenticated caller's validated claims, {@code null} when nobody is authenticated.
     * @param  claimName     the claim naming the tenant.
     * @param  claimedTenant the tenant the request's tenant header names, {@code null} when it carries none.
     * @return               the outcome.
     */
    static TokenTenant resolve(
        final @Nullable Map<String, ?> claims, final String claimName, final @Nullable String claimedTenant) {

        Objects.requireNonNull(claimName, "claimName");

        if (claims == null) {

            return ANONYMOUS;
        }
        return bind(tenantOf(claims.get(claimName)), claimedTenant);
    }

    private static TokenTenant bind(final @Nullable String tenant, final @Nullable String claimedTenant) {

        if (tenant == null) {

            return new Refused(TENANT_CLAIM_REQUIRED,
                "The authenticated token names no tenant, and the data it reaches belongs to one.");
        }

        if (claimedTenant != null && !claimedTenant.isBlank() && !claimedTenant.equals(tenant)) {

            return new Refused(TENANT_MISMATCH, "The tenant the request names is not the tenant of its token.");
        }
        return new Bound(tenant);
    }

    private static @Nullable String tenantOf(final @Nullable Object claim) {

        return switch (claim) {

            case final CharSequence text when !text.toString().isBlank() -> text.toString();
            case final Number number -> number.toString();
            case null, default -> null;
        };
    }

    /**
     * The token names the request's tenant.
     *
     * @param tenant the tenant to bind.
     */
    record Bound(String tenant) implements TokenTenant {}

    /**
     * Nobody is authenticated: the request runs without a tenant.
     */
    record Anonymous() implements TokenTenant {}

    /**
     * The request is refused with {@value #STATUS}.
     *
     * @param code   the stable code a client keys on, also the problem title.
     * @param detail the fixed explanation; it never echoes a tenant.
     */
    record Refused(String code, String detail) implements TokenTenant {

        /** The HTTP status of a refusal: the caller is known and may not reach the tenant it asked for. */
        public static final int STATUS = 403;

        /** The media type of {@link #problemDocument()}. */
        public static final String MEDIA_TYPE = "application/problem+json";

        /**
         * The refusal as an RFC 9457 problem document, the form every other refusal of the framework takes.
         *
         * <p>
         * Built from fixed text: nothing in it comes from the request, so there is nothing to escape.
         * </p>
         *
         * {@snippet :
         *
         * response.getOutputStream().write(refused.problemDocument().getBytes(StandardCharsets.UTF_8));
         * }
         *
         * @return the JSON document.
         */
        public String problemDocument() {

            return "{\"type\":\"about:blank\",\"title\":\""
                + code
                + "\",\"status\":"
                + STATUS
                + ",\"detail\":\""
                + detail
                + "\",\"code\":\""
                + code
                + "\"}";
        }
    }
}
