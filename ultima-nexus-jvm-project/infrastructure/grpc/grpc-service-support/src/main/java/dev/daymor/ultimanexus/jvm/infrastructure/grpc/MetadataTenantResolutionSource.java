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

import java.util.Locale;
import java.util.Objects;

import io.grpc.Metadata;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantResolutionSource;

/**
 * Exposes a gRPC call's metadata to a {@code TenantIdentifierResolver} as the request headers the resolver reads.
 *
 * <p>
 * A header is read under its lower-case name, the only form gRPC metadata keys take, so the HTTP spelling of the
 * configured tenant header ({@code X-Tenant-Id}) finds the {@code x-tenant-id} key a client sends. A name ending
 * in {@value Metadata#BINARY_HEADER_SUFFIX} names a binary key, which carries bytes rather than a tenant
 * identifier, and is read as absent. Like every resolution source it is read before authentication and says nothing
 * about the caller: a tenant read from a token claim is the token strategy's, which reads it from the authenticated
 * caller rather than from the request.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class MetadataTenantResolutionSource implements TenantResolutionSource {

    /** The call's metadata. */
    private final Metadata headers;

    /**
     * Creates the source over a call's metadata.
     *
     * @param headers the call's metadata.
     */
    MetadataTenantResolutionSource(final Metadata headers) {

        this.headers = Objects.requireNonNull(headers, "headers");
    }

    @Override
    public @Nullable String header(final String name) {

        final String key = name.toLowerCase(Locale.ROOT);

        if (key.endsWith(Metadata.BINARY_HEADER_SUFFIX)) {

            return null;
        }
        return headers.get(Metadata.Key.of(key, Metadata.ASCII_STRING_MARSHALLER));
    }
}
