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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantResolutionSource;

/**
 * Adapts an {@link HttpServletRequest} onto the vendor-neutral
 * {@link TenantResolutionSource} the tenant resolvers read, so a tenant
 * resolver never imports the servlet API.
 *
 * <p>
 * The source records the name of every header a resolver reads, so the
 * tenant filter can name them in the reply's {@code Vary} header: the
 * tenant they carry changes the reply. Not thread-safe; one instance
 * serves one request.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TenantResolutionSource
 * @since  0.9.0
 */
public final class HttpTenantResolutionSource implements TenantResolutionSource {

    /** The inbound request supplying headers. */
    private final HttpServletRequest request;

    /** The names of the headers read so far, in reading order. */
    private final Set<String> readHeaderNames = new LinkedHashSet<>();

    /**
     * Creates a resolution source over {@code request}.
     *
     * @param request the inbound request supplying headers.
     */
    public HttpTenantResolutionSource(final HttpServletRequest request) {

        this.request = Objects.requireNonNull(request, "request");
    }

    @Override
    public @Nullable String header(final String name) {

        readHeaderNames.add(name);
        return request.getHeader(name);
    }

    /**
     * Returns the names of the headers read through this source, in reading order, whether the request carried
     * them or not.
     *
     * {@snippet :
     *
     * resolver.resolve(source);
     * source.headersRead().forEach(name -> response.addHeader(HttpHeaders.VARY, name));
     * }
     *
     * @return the header names read, never {@code null}.
     */
    public Set<String> headersRead() {

        return Collections.unmodifiableSet(readHeaderNames);
    }
}
