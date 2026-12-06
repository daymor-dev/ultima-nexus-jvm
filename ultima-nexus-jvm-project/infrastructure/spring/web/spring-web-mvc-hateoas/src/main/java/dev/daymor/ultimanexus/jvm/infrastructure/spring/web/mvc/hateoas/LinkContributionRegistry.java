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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

import org.springframework.core.ResolvableType;

import dev.daymor.ultimanexus.jvm.adapter.input.web.hateoas.LinkContribution;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Runtime registry that groups every
 * {@link LinkContribution} bean by the entity type it targets, so
 * a generated {@code {Entity}LinkBuilder} can fetch the
 * applicable contributions once at construction time and avoid
 * any per-request bean lookup.
 *
 * <p>
 * The registry inspects each contribution's declared generic
 * {@code M} parameter via Spring's {@link ResolvableType}, indexes
 * the contributions by that exact entity {@link Class}, and serves
 * a {@link #contributionsFor(Class)} lookup that returns an
 * unmodifiable list in the order Spring's bean factory delivered
 * the contributions (which honours
 * {@code @Order} / {@code Ordered} when set; otherwise bean-name
 * order, which is stable per application context).
 * </p>
 *
 * <p>
 * Subclass contributions are honoured: a contribution declared
 * for an entity's superclass or interface contributes to the
 * subclass's lookup too. Lookups are cached per-class on first
 * read so the resolution pass runs once per concrete entity
 * class.
 * </p>
 *
 * <p>
 * Contributions whose generic {@code M} cannot be resolved
 * (raw-typed beans) are rejected at construction time with an
 * {@link IllegalStateException} — the registry refuses to silently
 * drop a contribution the application meant to register.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    LinkContribution
 * @since  0.9.0
 */
public final class LinkContributionRegistry {

    /** Contributions keyed by their declared entity class — direct lookups, no inheritance walk. */
    private final Map<Class<?>, List<LinkContribution<?, ?>>> directIndex;

    /** Per-entity-class resolved contribution lists, cached after the first {@link #contributionsFor(Class)} call. */
    private final ConcurrentMap<Class<?>, List<LinkContribution<?, ?>>> resolvedCache = new ConcurrentHashMap<>();

    /**
     * Builds a registry from the given contribution beans.
     *
     * <p>
     * Each contribution's declared {@code M} type parameter is
     * resolved via {@link ResolvableType}; contributions whose
     * {@code M} cannot be resolved (raw-typed beans) are rejected.
     * </p>
     *
     * @param  contributions         Every {@link LinkContribution}
     *                               bean Spring discovered;
     *                               iteration order is preserved
     *                               in per-entity lookup results.
     * @throws IllegalStateException If any contribution's generic
     *                               {@code M} parameter cannot be
     *                               resolved.
     */
    public LinkContributionRegistry(final Collection<? extends LinkContribution<?, ?>> contributions) {

        Objects.requireNonNull(contributions, "contributions");
        this.directIndex = buildIndex(contributions);
    }

    private static Map<Class<?>, List<LinkContribution<?, ?>>> buildIndex(
        final Collection<? extends LinkContribution<?, ?>> contributions) {

        final Map<Class<?>, List<LinkContribution<?, ?>>> mutable = new LinkedHashMap<>();
        final Function<Class<?>, List<LinkContribution<?, ?>>> accumulatorFactory = key -> new ArrayList<>();

        for (final LinkContribution<?, ?> contribution: contributions) {

            final Class<?> entityClass = resolveEntityClass(contribution);
            mutable.computeIfAbsent(entityClass, accumulatorFactory).add(contribution);
        }
        mutable.replaceAll((key, value) -> Collections.unmodifiableList(value));
        return Collections.unmodifiableMap(mutable);
    }

    /**
     * Returns the contributions that apply to {@code entityClass}
     * — both contributions declared for the exact class and
     * contributions declared for any of its supertypes
     * (superclasses or implemented interfaces).
     *
     * <p>
     * The returned list is unmodifiable and cached after the first
     * call for a given class, so repeated lookups are an O(1) map
     * read. Contributions appear in the order Spring delivered
     * them (bean order); supertype contributions appear after the
     * exact-type contributions in the same delivery order.
     * </p>
     *
     * @param  entityClass The concrete entity class to look up;
     *                     never {@code null}.
     * @param  <I>         The entity identifier type.
     * @param  <M>         The entity type.
     * @return             An unmodifiable list of applicable
     *                     contributions; empty when no
     *                     contribution targets {@code entityClass}
     *                     or any of its supertypes.
     */
    @SuppressWarnings({
        "unchecked", "rawtypes"
    })
    public <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> List<LinkContribution<I, M>>
        contributionsFor(final Class<M> entityClass) {

        Objects.requireNonNull(entityClass, "entityClass");
        final List<LinkContribution<?, ?>> resolved = resolvedCache.computeIfAbsent(entityClass, this::resolve);
        return (List) resolved;
    }

    /**
     * Returns the total number of contributions registered.
     *
     * @return The contribution count across every entity type.
     */
    public int size() {

        int total = 0;

        for (final List<LinkContribution<?, ?>> list: directIndex.values()) {

            total += list.size();
        }
        return total;
    }

    /**
     * Returns whether the registry holds zero contributions.
     *
     * @return {@code true} when no contribution beans were
     *         registered.
     */
    public boolean isEmpty() {

        return directIndex.isEmpty();
    }

    private List<LinkContribution<?, ?>> resolve(final Class<?> entityClass) {

        final List<LinkContribution<?, ?>> exact = directIndex.get(entityClass);
        final List<LinkContribution<?, ?>> aggregated = new ArrayList<>();

        if (exact != null) {

            aggregated.addAll(exact);
        }

        for (final Map.Entry<Class<?>, List<LinkContribution<?, ?>>> entry: directIndex.entrySet()) {

            final Class<?> declaredType = entry.getKey();

            if (!declaredType.equals(entityClass) && declaredType.isAssignableFrom(entityClass)) {

                aggregated.addAll(entry.getValue());
            }
        }

        if (aggregated.isEmpty()) {

            return List.of();
        }
        return Collections.unmodifiableList(aggregated);
    }

    private static Class<?> resolveEntityClass(final LinkContribution<?, ?> contribution) {

        final ResolvableType contributionType
            = ResolvableType.forClass(LinkContribution.class, contribution.getClass());
        final ResolvableType entityType = contributionType.getGeneric(1);
        final Class<?> resolved = entityType.resolve();

        if (resolved == null || resolved.equals(Object.class) || resolved.equals(Identifiable.class)) {

            throw new IllegalStateException("Cannot resolve the entity type of LinkContribution bean "
                + contribution.getClass().getName()
                + ". Declare the generic parameters explicitly — "
                + "raw-typed contributions are rejected because the registry "
                + "would not know which entity to apply them to.");
        }
        return resolved;
    }
}
