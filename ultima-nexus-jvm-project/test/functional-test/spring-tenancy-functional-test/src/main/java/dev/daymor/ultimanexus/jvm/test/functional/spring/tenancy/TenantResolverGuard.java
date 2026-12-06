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

package dev.daymor.ultimanexus.jvm.test.functional.spring.tenancy;

import java.util.Locale;
import java.util.Objects;

/**
 * Stops a generated suite that runs against an application resolving the tenant
 * another way than the suite was generated for.
 *
 * <p>
 * How a suite names its tenant is decided when it is generated, by the
 * {@value #PROCESSOR_OPTION} processor option: a tenant header for
 * {@code HEADER}, the tenant signed into the caller's token for {@code CLAIM}.
 * The application decides at run time, by {@value #RESOLVER_PROPERTY}. When the
 * two disagree, every request of the suite would be refused (a header never
 * stands in for the token's tenant) or would read another tenant than the one it
 * seeded; the suite fails first, naming both settings.
 * </p>
 *
 * {@snippet :
 *
 * TenantResolverGuard.require("CLAIM", environment.getProperty("ultima-nexus.tenancy.resolver", "HEADER"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class TenantResolverGuard {

    /** The application property naming how the tenant is resolved. */
    public static final String RESOLVER_PROPERTY = "ultima-nexus.tenancy.resolver";

    /** The processor option naming the resolver the suites were generated for. */
    public static final String PROCESSOR_OPTION = "ultimanexus.tenancy.resolver";

    private TenantResolverGuard() {

        // Not instantiable
    }

    /**
     * Fails unless the application resolves the tenant the way the suite was
     * generated for. Spring binds the property case-insensitively, so the
     * comparison is too.
     *
     * @param  generatedFor          the resolver the suite was generated for.
     * @param  configured            the resolver the application runs with.
     * @throws IllegalStateException when the two differ.
     */
    public static void require(final String generatedFor, final String configured) {

        Objects.requireNonNull(generatedFor, "generatedFor");
        Objects.requireNonNull(configured, "configured");

        if (!normalised(generatedFor).equals(normalised(configured))) {

            throw new IllegalStateException("The generated suites name the tenant for "
                + RESOLVER_PROPERTY
                + "="
                + normalised(generatedFor)
                + " (the "
                + PROCESSOR_OPTION
                + " processor option), but the application "
                + "runs with "
                + RESOLVER_PROPERTY
                + "="
                + normalised(configured)
                + ": set the processor option to "
                + "the resolver the application runs with.");
        }
    }

    private static String normalised(final String resolver) {

        return resolver.trim().toUpperCase(Locale.ROOT);
    }
}
