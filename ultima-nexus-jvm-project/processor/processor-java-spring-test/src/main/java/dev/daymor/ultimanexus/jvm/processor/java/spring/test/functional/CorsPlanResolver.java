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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SourceSecurityConfigReader;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the {@link CorsPlan} for an entity carrying a per-entity
 * {@code @Secured(cors = @Cors(...))} overlay.
 *
 * <p>
 * The generated {@code FTCorsPreflightTest} issues preflight requests
 * from a concrete allowed origin and asserts the response echoes it, so
 * the suite only applies when the entity's {@code @Cors} declares at
 * least one explicit non-wildcard origin. Entities that inherit the
 * runtime CORS configuration, or that allow every origin via
 * {@code "*"}, resolve to {@code null} — there is no fixed origin the
 * preflight could assert against.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CorsPlanResolver {

    /** The wildcard origin, which carries no fixed origin to assert. */
    private static final String WILDCARD = "*";

    /** Fallback method probed when {@code @Cors(methods = ...)} is left to the runtime default. */
    private static final String DEFAULT_METHOD = "GET";

    private CorsPlanResolver() {

        // Not instantiable
    }

    /**
     * Resolves the CORS preflight seed plan, or {@code null} when the
     * entity declares no per-entity {@code @Cors} overlay with an
     * explicit non-wildcard origin.
     *
     * @param  element     the entity source element
     * @param  metadata    the resolved entity metadata
     * @param  environment the source environment (for security validation)
     * @return             the resolved plan, or {@code null}
     */
    static @Nullable
        CorsPlan resolve(final SourceType element, final EntityMetadata metadata, final SourceEnvironment environment) {

        final SecurityConfig security = SourceSecurityConfigReader.read(element, environment);

        if (!security.enabled()) {

            return null;
        }
        final SecurityCorsConfig cors = security.cors();
        final String allowedOrigin = firstConcreteOrigin(cors.origins());

        if (allowedOrigin == null) {

            return null;
        }
        return new CorsPlan(EmitterSupport.apiPath(metadata.restPath()), allowedOrigin,
            firstAllowedMethod(cors.methods()));
    }

    private static String firstAllowedMethod(final List<String> methods) {

        if (methods.isEmpty()) {

            return DEFAULT_METHOD;
        }
        return methods.get(0);
    }

    private static @Nullable String firstConcreteOrigin(final List<String> origins) {

        for (final String origin: origins) {

            if (!WILDCARD.equals(origin)) {

                return origin;
            }
        }
        return null;
    }
}
