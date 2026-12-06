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

package dev.daymor.ultimanexus.jvm.application.contract.logging;

/**
 * Canonical names for the correlation keys the framework binds onto
 * the {@link LoggingContext} for every request.
 *
 * <p>
 * The names follow the Elastic Common Schema (ECS) field names so
 * that a Spring Boot 3.4+ application with
 * {@code logging.structured.format.console=ecs} emits records whose
 * correlation fields parse cleanly under ECS without per-field
 * remapping. {@link #REQUEST_ID} mirrors {@code http.request.id};
 * {@link #TENANT_ID} aligns with the multi-tenancy field used by the
 * framework's {@code @TenantScoped} entities.
 * </p>
 *
 * <p>
 * Trace and span identifiers are <strong>not</strong> in this set:
 * when the tracing starter is present, Micrometer Tracing already
 * binds {@code traceId} / {@code spanId} into the same diagnostic
 * context under its own standard key names, and both the plain-text
 * correlation pattern and the structured ECS / Logstash encoders pick
 * them up automatically. The framework binds only the correlation
 * fields the platform does not supply, so a trace id appears exactly
 * once rather than under two competing key names.
 * </p>
 *
 * <p>
 * Codegen never references these constants directly — the runtime
 * {@link LoggingContext} implementation owns the binding. They live
 * in the contract layer so generated tests and downstream
 * frameworks have a stable name set to assert against.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    LoggingContext
 * @since  0.9.0
 */
public final class CorrelationKeys {

    /**
     * Authenticated principal name; bound from the framework's
     * security context for the duration of a request, absent on
     * anonymous calls. Mirrors the ECS {@code user.name} field.
     */
    public static final String USER = "user.name";

    /**
     * Request-scoped correlation id, generated server-side or read
     * from the inbound {@code X-Request-ID} / {@code traceparent}
     * header.
     */
    public static final String REQUEST_ID = "http.request.id";

    /**
     * Tenant identifier for multi-tenant deployments.
     */
    public static final String TENANT_ID = "tenant.id";

    private CorrelationKeys() {

        // Not instantiable
    }
}
