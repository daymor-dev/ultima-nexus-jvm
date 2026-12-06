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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection;

import java.io.Serializable;
import java.util.Map;

import jakarta.persistence.EntityManager;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.ProjectionLeafRegistries;
import dev.daymor.ultimanexus.jvm.application.contract.projection.ProjectionLeafRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldReadException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.projection.OnTheFlyProjectionResolver;

/**
 * Shared support interface holding the per-entity wiring the
 * on-the-fly {@code ?fields=} controller handlers consume — the
 * {@link OnTheFlyProjectionResolver} bean, the
 * {@link ProjectionLeafRegistries} lookup, the JPA
 * {@link EntityManager}, and the entity {@link Class} — plus the
 * shared {@code resolveOrThrow} / {@code executeOnTheFly} helpers
 * the find-all handlers reuse.
 *
 * <p>
 * No {@code @GetMapping}-annotated default method lives here so
 * extending interfaces are free to declare exactly one handler
 * each at the on-the-fly route without Spring MVC raising an
 * ambiguous-mapping exception. The {@link MvcControllerFindAllOnTheFlyProjected}
 * and {@link MvcControllerFindAllFilteredOnTheFlyProjected}
 * interfaces are the public surfaces — they extend this support
 * interface and add their respective handler default methods.
 * </p>
 *
 * <p>
 * Implementations are typically generated; hand-written controllers
 * may also implement it directly when wiring a custom routing path
 * or path layout.
 * </p>
 *
 * @param  <I_ADAPTED> The adapted ID type of the entity.
 * @param  <M>         The {@link Identifiable} source entity the
 *                     ad-hoc projection views.
 * @author             Malcolm Rozé
 * @see                MvcControllerFindAllOnTheFlyProjected
 * @see                MvcControllerFindAllFilteredOnTheFlyProjected
 * @since              0.9.0
 */
public interface MvcControllerOnTheFlyProjectedSupport<I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable,
    M extends Identifiable<I_ADAPTED>> {

    /**
     * Returns the on-the-fly projection resolver bean.
     *
     * @return the resolver.
     */
    OnTheFlyProjectionResolver getOnTheFlyProjectionResolver();

    /**
     * Returns the application-scoped lookup of per-entity
     * {@link ProjectionLeafRegistry} instances.
     *
     * @return the registries lookup.
     */
    ProjectionLeafRegistries getProjectionLeafRegistries();

    /**
     * Returns the JPA {@link EntityManager} the resolver runs its
     * Criteria query against.
     *
     * @return the entity manager.
     */
    EntityManager getOnTheFlyProjectedEntityManager();

    /**
     * Returns the entity class the registry lookup keys on.
     *
     * @return the entity class.
     */
    Class<M> getOnTheFlyProjectedModelClass();

    /**
     * Returns the response DTO class used to look up
     * {@code @RestrictedField} configuration in
     * {@link #getOnTheFlyRestrictedFieldRegistry()}, or
     * {@code null} when the entity carries no
     * {@code @Secured(fieldAccess = true)} configuration. The
     * default implementation returns {@code null} so the
     * field-authorisation gate in {@link #resolveFields(FieldsParam)}
     * becomes a no-op for un-secured entities.
     *
     * @return the response DTO class, or {@code null} when no
     *         restricted-field gate applies to this controller.
     */
    @Nullable
    default Class<?> getOnTheFlyRestrictedFieldDtoClass() {

        return null;
    }

    /**
     * Returns the {@link RestrictedFieldRegistry} consulted by
     * {@link #resolveFields(FieldsParam)} when the controller's
     * entity carries {@code @Secured(fieldAccess = true)}, or
     * {@code null} when field-access security is not in play. The
     * default implementation returns {@code null} so the
     * field-authorisation gate becomes a no-op for un-secured
     * entities.
     *
     * @return the registry, or {@code null} when no
     *         restricted-field gate applies to this controller.
     */
    @Nullable
    default RestrictedFieldRegistry getOnTheFlyRestrictedFieldRegistry() {

        return null;
    }

    /**
     * Returns the {@link SecurityContextAccessor} consulted by
     * {@link #resolveFields(FieldsParam)} when the controller's
     * entity carries {@code @Secured(fieldAccess = true)}, or
     * {@code null} when no security accessor is wired (un-secured
     * entities). The default implementation returns {@code null}
     * so the field-authorisation gate becomes a no-op.
     *
     * @return the accessor, or {@code null} when no
     *         restricted-field gate applies to this controller.
     */
    @Nullable
    default SecurityContextAccessor getOnTheFlySecurityContextAccessor() {

        return null;
    }

    /**
     * Returns the rows the caller may read, which every on-the-fly read is
     * joined to, or {@code null} when the entity's rows are not narrowed.
     *
     * <p>
     * An on-the-fly read queries the entity directly and so bypasses the service
     * and the persistence adapter that narrow every other read of an owned entity.
     * The generated controller of an owned entity overrides this with the entity's
     * read scope; the default is for an entity whose rows every caller may read.
     * </p>
     *
     * @return the read scope, or {@code null} when none applies.
     */
    @Nullable
    default Specification<M> getOnTheFlyRowScope() {

        return null;
    }

    /**
     * Joins a read's own specification to the controller's row scope.
     *
     * <p>
     * The scope is mandatory and the specification optional, so they are
     * AND-ed rather than one replacing the other: a request's filter must never
     * be able to widen the rows the caller may read.
     * </p>
     *
     * @param  scope the controller's row scope, or {@code null}.
     * @param  spec  the read's own specification, or {@code null}.
     * @param  <T>   the entity type.
     * @return       the specification the read runs with, or {@code null}
     *               for an unnarrowed, unfiltered read.
     */
    @Nullable
    static <
        T> Specification<T> narrowed(final @Nullable Specification<T> scope, final @Nullable Specification<T> spec) {

        final Specification<T> narrowed;

        if (scope == null) {

            narrowed = spec;
        } else if (spec == null) {

            narrowed = scope;
        } else {

            narrowed = scope.and(spec);
        }
        return narrowed;
    }

    /**
     * Resolves the {@link FieldsParam} against this controller's
     * registry and dispatches to the on-the-fly resolver,
     * returning the resulting page of map rows.
     *
     * @param  fields The parsed {@code ?fields=} parameter.
     * @param  spec   Optional {@link Specification}; {@code null}
     *                for the unfiltered handler.
     * @param  query  The page request and ordering.
     * @return        The page of map rows.
     */
    default Page<Map<String, Object>> executeOnTheFly(
        final FieldsParam fields, final @Nullable Specification<M> spec, final FindAllQuery<M> query) {

        final Map<String, ProjectionLeafRegistry.Registration> resolved = resolveFields(fields);
        return getOnTheFlyProjectionResolver().findAll(getOnTheFlyProjectedEntityManager(),
            getOnTheFlyProjectedModelClass(), resolved, narrowed(getOnTheFlyRowScope(), spec), query);
    }

    /**
     * Resolves the {@link FieldsParam} against this controller's
     * registry, throwing {@link InvalidInputException} on lookup
     * failure or unknown field names and
     * {@link RestrictedFieldReadException} on an explicit ask for
     * a {@code @RestrictedField(onRead = true)} component the
     * current principal lacks the role to read.
     *
     * <p>
     * The restricted-field gate is a no-op unless every one of
     * {@link #getOnTheFlyRestrictedFieldRegistry()},
     * {@link #getOnTheFlySecurityContextAccessor()}, and
     * {@link #getOnTheFlyRestrictedFieldDtoClass()} returns a
     * non-null value — which the framework's code generator only
     * arranges when the entity carries
     * {@code @Secured(fieldAccess = true)}. Un-secured entities
     * (the bare-{@code @Queryable} default) keep the cheaper
     * registry-only path.
     * </p>
     *
     * @param  fields                       The parsed
     *                                      {@code ?fields=}
     *                                      parameter.
     * @return                              The resolved {@link
     *                                      ProjectionLeafRegistry.Registration}
     *                                      map keyed in request
     *                                      order.
     * @throws RestrictedFieldReadException when the request names
     *                                      a {@code @RestrictedField(onRead = true)}
     *                                      component the principal
     *                                      lacks a role for; maps
     *                                      to HTTP 403.
     */
    default Map<String, ProjectionLeafRegistry.Registration> resolveFields(final FieldsParam fields) {

        final Class<M> modelClass = getOnTheFlyProjectedModelClass();
        final ProjectionLeafRegistry registry = getProjectionLeafRegistries().find(modelClass);

        if (registry == null) {

            throw new InvalidInputException("?fields= is not supported for this resource (no @Queryable declaration)");
        }
        final ProjectionLeafRegistry.FieldsResolution resolution = registry.resolveAll(fields.fieldNames());

        if (!resolution.fullyResolved()) {

            throw new InvalidInputException(
                "Unknown projection field(s) " + resolution.unknown() + "; available: " + registry.availableNames());
        }
        enforceRestrictedFieldGate(resolution.resolved().keySet());
        return resolution.resolved();
    }

    /**
     * Enforces the {@code @RestrictedField(onRead = true)} gate
     * against the requested field names. Returns silently when the
     * gate is not configured (any of the three getters returns
     * {@code null}) — the framework's code generator only emits
     * non-null getters when the entity carries
     * {@code @Secured(fieldAccess = true)}.
     *
     * @param  requestedFields              the field names the
     *                                      principal explicitly
     *                                      asked for; iteration
     *                                      order matches the
     *                                      request.
     * @throws RestrictedFieldReadException at the first field the
     *                                      principal lacks a role
     *                                      for.
     */
    private void enforceRestrictedFieldGate(final Iterable<String> requestedFields) {

        final RestrictedFieldRegistry registry = getOnTheFlyRestrictedFieldRegistry();
        final SecurityContextAccessor accessor = getOnTheFlySecurityContextAccessor();
        final Class<?> dtoClass = getOnTheFlyRestrictedFieldDtoClass();

        if (registry == null || accessor == null || dtoClass == null) {

            return;
        }

        for (final String fieldName: requestedFields) {

            final RuntimeRestrictedFieldConfig config = registry.forField(dtoClass, fieldName);

            if (config == null || !config.onRead()) {

                continue;
            }

            if (!hasAnyRole(accessor, config.roles())) {

                throw new RestrictedFieldReadException(fieldName);
            }
        }
    }

    /**
     * Returns whether the principal holds at least one of the
     * supplied roles. An empty role set treats every authenticated
     * principal as authorised — matches the framework's documented
     * "any role from the configured list" semantic.
     *
     * @param  accessor the security-context accessor.
     * @param  roles    the {@code @RestrictedField}-configured role
     *                  set.
     * @return          {@code true} when authorised.
     */
    private static boolean hasAnyRole(final SecurityContextAccessor accessor, final Iterable<String> roles) {

        for (final String role: roles) {

            if (accessor.hasRole(role)) {

                return true;
            }
        }
        return false;
    }
}
