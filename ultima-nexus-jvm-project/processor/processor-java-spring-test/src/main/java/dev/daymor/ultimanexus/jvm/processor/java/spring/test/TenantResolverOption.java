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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * How the application the generated suites run against resolves a request's
 * tenant, declared once in the build through the {@value #OPTION} processor
 * option.
 *
 * <p>
 * The application reads it from {@code ultima-nexus.tenancy.resolver} at run
 * time, which the generator cannot see; the build states the same value to the
 * generator. Under {@link #HEADER} a suite names its tenant in the tenant header.
 * Under {@link #CLAIM} the application binds only the tenant of the caller's
 * validated token and a header never stands in for it, so every suite keeps the
 * security chain on and signs its tenant into the token of every request it
 * sends. A generated suite checks at run time that the application resolves the
 * tenant as declared here, so the two cannot drift apart silently.
 * </p>
 *
 * {@snippet :
 *
 * TenantResolverOption resolver = TenantResolverOption.from(processingEnv.getOptions());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum TenantResolverOption {

    /** The tenant is read from a request header; the default, as at run time. */
    HEADER,

    /** The tenant is read from a claim of the caller's validated token. */
    CLAIM;

    /** The processor option naming the resolver, the runtime property's name in the processor-option form. */
    public static final String OPTION = "ultimanexus.tenancy.resolver";

    /**
     * Resolves the option, {@link #HEADER} when it is absent.
     *
     * <p>
     * A value naming no resolver fails rather than falling back: a typo would
     * otherwise generate suites sending a header to an application that only
     * trusts the token.
     * </p>
     *
     * @param  options                  the processor options.
     * @return                          the resolver.
     * @throws IllegalArgumentException when the option names no resolver.
     */
    public static TenantResolverOption from(final Map<String, String> options) {

        final @Nullable String value = options.get(OPTION);

        if (value == null || value.isBlank()) {

            return HEADER;
        }
        final String token = value.trim().toUpperCase(Locale.ROOT);

        for (final TenantResolverOption candidate: values()) {

            if (candidate.name().equals(token)) {

                return candidate;
            }
        }
        throw new IllegalArgumentException("-A"
            + OPTION
            + "="
            + value
            + " names no tenant resolver: use HEADER or "
            + "CLAIM, the value ultima-nexus.tenancy.resolver has in the application the generated suites run "
            + "against.");
    }

    /**
     * Returns whether the tenant is read from the caller's token.
     *
     * @return {@code true} for {@link #CLAIM}
     */
    public boolean tenantFromToken() {

        return this == CLAIM;
    }
}
