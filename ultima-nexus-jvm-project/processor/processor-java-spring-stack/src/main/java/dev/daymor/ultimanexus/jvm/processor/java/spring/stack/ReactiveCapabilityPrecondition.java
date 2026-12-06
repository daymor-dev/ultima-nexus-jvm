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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Rejects the capabilities whose only implementation is blocking on an
 * entity whose stack is reactive.
 *
 * <p>
 * Spring's cache abstraction is synchronous: {@code @Cacheable} stores
 * whatever the method returns, and a reactive service returns a publisher
 * — an unsubscribed recipe for a value, not the value. Caching one stores
 * the recipe and replays it, so every "hit" re-runs the query it was
 * supposed to avoid, and a publisher that can only be subscribed once
 * yields an error on the second hit instead. Neither failure is visible at
 * compile time.
 * </p>
 *
 * <p>
 * The reactive service generator emits neither the cache weave nor the
 * observation weave. Per-field authorization fails the same way from the other
 * end: the restriction is registered against the entity's generated DTO,
 * and the reactive REST adapter serializes the entity, so the lookup never
 * matches.
 * </p>
 *
 * <p>
 * Without this check any of them on a reactive entity is silently dropped:
 * it reads as honoured, nothing enforces it, and the only symptoms are
 * throughput that never improves, a timing that measures assembly rather
 * than work, and restricted fields disclosed
 * in full to every caller. Each is a security or correctness failure that
 * looks like success, so rejecting them names the situation while the author
 * is still looking at the annotation. {@code @TenantScoped} is not among them: the R2DBC adapter states the
 * tenant in every statement, and {@link TenantScopePrecondition} owns where the tenant scope is honoured on every
 * stack.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = ReactiveCapabilityPrecondition.check(adapterPlan, capabilities, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    CachedConfig
 * @since  0.9.0
 */
// Every diagnostic here goes through the environment; PMD reads each error(..) call as an unguarded
// logger call, so the exemption is declared once for the class rather than on each branch.
@SuppressWarnings("PMD.GuardLogStatement")
public final class ReactiveCapabilityPrecondition {

    private ReactiveCapabilityPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that a reactive entity declares no blocking-only capability, reading
     * every capability from the entity's resolved metadata.
     *
     * {@snippet :
     *
     * boolean ok = ReactiveCapabilityPrecondition.check(metadata, type, environment);
     * }
     *
     * @param  metadata    the entity's resolved metadata.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when every declared capability is
     *                     supported; {@code false} when one was rejected.
     */
    public static
        boolean check(final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        final DtoContext dtoContext = metadata.dtoContext();
        return check(metadata.adapterPlan(),
            new BlockingOnlyCapabilities(dtoContext.cachedConfig(), dtoContext.observedConfig(),
                dtoContext.securityConfig(), metadata.ownership(), metadata.ownerIsRelationship()),
            origin, environment);
    }

    /**
     * Verifies that a reactive entity declares no blocking-only capability.
     *
     * <p>
     * The check is inert — and returns {@code true} — for an entity that is
     * not reactive. Otherwise every unsupported capability it declares is
     * reported as an error anchored on {@code origin}, and the method
     * returns {@code false}.
     * </p>
     *
     * @param  adapterPlan  the entity's resolved adapter plan.
     * @param  capabilities the resolved blocking-only capability configs.
     * @param  origin       the declaration to anchor diagnostics on.
     * @param  environment  the environment diagnostics are reported through.
     * @return              {@code true} when every declared capability is
     *                      supported; {@code false} when one was rejected.
     */
    public static boolean check(
        final AdapterPlan adapterPlan, final BlockingOnlyCapabilities capabilities, final SourceElement origin,
        final SourceEnvironment environment) {

        if (!adapterPlan.isReactive()) {

            return true;
        }
        boolean supported = true;

        if (capabilities.cached().emitsServiceAnnotations()) {

            environment.error("@Cached cannot be applied to a reactive entity: Spring's cache abstraction stores a "
                + "method's return value, and a reactive service returns a publisher rather than the value it will "
                + "emit — caching one would replay the query instead of its result. Declare "
                + "@Cached(service = CacheTier.OFF) to keep only the HTTP Cache-Control header on the read replies "
                + "(a response header stores no value, and the reactive controller emits the same header the "
                + "blocking one does), or remove @Cached, or move the entity to a blocking stack (@ExposeRest with "
                + "a blocking @Persist* adapter), where the cache weave applies.", origin);
            supported = false;
        }

        if (capabilities.security().fieldAccess()) {

            environment.error("@Secured(fieldAccess = true) cannot be applied to a reactive entity: per-field "
                + "authorization is registered against the entity's generated DTO, and the reactive REST adapter "
                + "serializes the entity itself — the restriction would be accepted and never applied, so every "
                + "restricted field would be disclosed in full to every caller. Remove fieldAccess, or move the "
                + "entity to a blocking stack (@ExposeRest with a blocking @Persist* adapter), where the DTO "
                + "carries the restriction. Entity-wide read and write roles are honoured on both stacks.", origin);
            supported = false;
        }

        if (!capabilities.ownership().narrowableWithoutJoin(capabilities.ownerIsRelationship())) {

            final String path = capabilities.ownership().ownerPath();
            final String property = capabilities.ownership().ownerProperty();
            environment.error("@OwnedBy cannot be applied to a reactive entity when the owner is reached through a "
                + "relationship: narrowing on it needs a join that the R2DBC adapter never emits, so the predicate "
                + "would be accepted and never applied and every row would be disclosed to every caller. The "
                + "declared owner path is "
                + path
                + ". Declare the owner as a column on this entity instead — a "
                + "scalar property, the relationship itself, or its id; naming the relationship "
                + property
                + " narrows on its foreign key. Or move the entity to the JPA stack, where the owner path is walked "
                + "through the relationship.", origin);
            supported = false;
        }

        if (capabilities.observed().enabled()) {

            environment.error("@Observed cannot be applied to a reactive entity: the observation is opened and "
                + "closed around the method's return, and a reactive service returns a publisher before any work "
                + "runs — so the recorded observation would time assembly rather than execution. Remove @Observed; "
                + "a reactive request is still covered by the http.server.requests observation, and the framework's "
                + "reactive correlation-id and user-context filters keep its log records traceable.", origin);
            supported = false;
        }
        return supported;
    }

    /**
     * The capabilities a reactive entity may declare but no reactive
     * implementation honours, grouped so the check reads as one question
     * rather than a widening parameter list.
     *
     * @param  cached              the resolved {@code @Cached} configuration.
     * @param  observed            the resolved {@code @Observed} configuration.
     * @param  security            the resolved {@code @Secured} configuration, read for
     *                             its per-field opt-in only; entity-wide roles apply to
     *                             both stacks.
     * @param  ownership           the resolved {@code @OwnedBy} declaration. Scalar and
     *                             to-one-relationship owners are honoured on both
     *                             stacks; only a path reaching past the relationship is
     *                             blocking-only.
     * @param  ownerIsRelationship whether the owning property is a to-one
     *                             relationship, which decides the column the
     *                             owner is compared against.
     * @author                     Malcolm Rozé
     * @since                      0.9.0
     */
    public record BlockingOnlyCapabilities(
        CachedConfig cached, ObservedConfig observed, SecurityConfig security, OwnershipConfig ownership,
        boolean ownerIsRelationship) {}
}
