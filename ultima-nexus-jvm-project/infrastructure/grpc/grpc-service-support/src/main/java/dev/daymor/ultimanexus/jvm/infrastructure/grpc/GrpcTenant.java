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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import java.util.Map;
import java.util.Objects;

import io.grpc.Metadata;
import io.grpc.Status;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TokenTenant;

/**
 * The tenant a gRPC call runs as, as a {@link GrpcTenantResolver} decides it from the call.
 * <ul>
 * <li>{@link Bound} — the call runs as the tenant, bound around every callback of the call;</li>
 * <li>{@link Unbound} — the call runs with no tenant, and every tenant-scoped store refuses its work with
 * {@code INVALID_ARGUMENT};</li>
 * <li>{@link Refused} — the call is closed with {@code PERMISSION_DENIED} before the procedure starts.</li>
 * </ul>
 *
 * {@snippet :
 *
 * GrpcTenant tenant = new GrpcTenant.Bound("acme");
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcTenantInterceptor
 * @since  0.9.0
 */
public sealed interface GrpcTenant permits GrpcTenant.Bound, GrpcTenant.Unbound, GrpcTenant.Refused {

    /**
     * Decides the tenant of a call from the authenticated caller's validated claims, by the rule every transport
     * applies under claim resolution ({@link TokenTenant#resolve(Map, String, String)}).
     *
     * <p>
     * A call nobody authenticated runs with no tenant; the token's tenant is bound; a token naming no single tenant
     * is refused ({@value Refused#TENANT_CLAIM_REQUIRED}), and so is a tenant header that disagrees with the token
     * ({@value Refused#TENANT_MISMATCH}), each with {@code PERMISSION_DENIED} and the same code as on HTTP.
     * </p>
     *
     * {@snippet :
     *
     * GrpcTenant tenant = GrpcTenant.ofToken(Map.of("tenant_id", "acme"), "tenant_id", null);
     * }
     *
     * @param  claims        the authenticated caller's validated claims, {@code null} when nobody is authenticated.
     * @param  claimName     the claim naming the tenant.
     * @param  claimedTenant the tenant the call's tenant header names, {@code null} when it names none.
     * @return               the outcome.
     */
    static GrpcTenant ofToken(
        final @Nullable Map<String, ?> claims, final String claimName, final @Nullable String claimedTenant) {

        return switch (TokenTenant.resolve(claims, claimName, claimedTenant)) {

            case final TokenTenant.Bound bound -> new Bound(bound.tenant());
            case TokenTenant.Anonymous _ -> new Unbound();
            case final TokenTenant.Refused refused -> new Refused(refused.code(), refused.detail());
        };
    }

    /**
     * The call runs as {@code tenant}.
     *
     * @param tenant the tenant to bind.
     */
    record Bound(String tenant) implements GrpcTenant {

        /**
         * Validates the tenant.
         *
         * @param tenant the tenant to bind.
         */
        public Bound {

            Objects.requireNonNull(tenant, "tenant");
        }
    }

    /** The call runs with no tenant bound. */
    record Unbound() implements GrpcTenant {}

    /**
     * The call is refused before its procedure starts.
     *
     * @param code   the stable code a client keys on, carried in the trailers.
     * @param detail the fixed explanation; it never echoes a tenant.
     */
    record Refused(String code, String detail) implements GrpcTenant {

        /** The code of the refusal of an authenticated caller whose token names no tenant. */
        public static final String TENANT_CLAIM_REQUIRED = TokenTenant.TENANT_CLAIM_REQUIRED;

        /** The code of the refusal of a tenant header that disagrees with the caller's token. */
        public static final String TENANT_MISMATCH = TokenTenant.TENANT_MISMATCH;

        /**
         * Validates the refusal.
         *
         * @param code   the stable code a client keys on.
         * @param detail the fixed explanation.
         */
        public Refused {

            Objects.requireNonNull(code, "code");
            Objects.requireNonNull(detail, "detail");
        }

        /**
         * Returns the status the call is closed with: the caller is known and may not reach the tenant it asked for.
         *
         * @return the status.
         */
        public Status status() {

            return Status.PERMISSION_DENIED.withDescription(detail);
        }

        /**
         * Returns the trailers the call is closed with, carrying {@link #code()} under
         * {@link GrpcErrorMapper#CODE_KEY}, where every other refusal of the framework carries its code.
         *
         * @return fresh trailers.
         */
        public Metadata trailers() {

            final Metadata trailers = new Metadata();

            trailers.put(GrpcErrorMapper.CODE_KEY, code);
            return trailers;
        }
    }
}
