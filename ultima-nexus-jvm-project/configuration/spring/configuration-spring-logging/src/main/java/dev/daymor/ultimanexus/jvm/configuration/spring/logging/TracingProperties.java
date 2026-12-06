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

package dev.daymor.ultimanexus.jvm.configuration.spring.logging;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Runtime toggles for the framework's request-tracing correlation,
 * bound from the {@code ultima-nexus.tracing.*} property tree.
 *
 * <p>
 * Distributed-trace identifiers ({@code traceId} / {@code spanId}) are
 * placed into MDC by Micrometer Tracing and Spring Boot automatically
 * once a tracer and bridge (for example the OpenTelemetry bridge) are
 * on the classpath — the framework does not duplicate that. These
 * properties govern only the one correlation field the platform does
 * not supply on its own: the authenticated principal's name, bound as
 * the ECS {@code user.name} MDC field for the duration of each
 * request.
 * </p>
 *
 * {@snippet :
 * # application.properties (showing every default)
 * # ultima-nexus.tracing.enabled = true        (disables the whole tracing auto-config when false)
 * # ultima-nexus.tracing.include-user = true    (bind the authenticated principal as the user.name MDC field)
 * }
 *
 * @param  enabled     whether the framework's tracing correlation is
 *                     wired; when {@code false} the auto-config backs
 *                     off and no user MDC filter is registered.
 *                     Defaults to {@code true}.
 * @param  includeUser whether the authenticated principal name is
 *                     bound onto MDC as {@code user.name} for each
 *                     request; ignored on anonymous calls. Defaults to
 *                     {@code true}.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.tracing")
public record TracingProperties(@DefaultValue("true") boolean enabled, @DefaultValue("true") boolean includeUser) {

    /** Programmatic factory for tests and explicit overrides. */
    public static TracingProperties defaults() {

        return new TracingProperties(true, true);
    }
}
