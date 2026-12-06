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

package dev.daymor.ultimanexus.jvm.application.contract.filter.path;

import java.util.Objects;

/**
 * A type-safe non-terminal path to an embeddable property — a
 * scoping node used to chain through to an inner leaf.
 *
 * <p>
 * Embeddables ({@code @Embeddable} value objects) live inline in
 * the owning entity's table; predicates against their members
 * resolve via the same {@code path.get(member)} chain as the
 * owning entity's scalars. {@code EmbeddablePath} carries the
 * embeddable's segment ({@code "address"}) and its
 * {@link #through} methods produce the inner leaf path with the
 * segment prepended ({@code "address.city"}).
 * </p>
 *
 * {@snippet :
 *
 * FilterPredicate p = CompanyPaths.ADDRESS.through(AddressPaths.CITY).iEq("springfield");
 * }
 *
 * @param  <P> the inner-paths type — typically the generated
 *             {@code {Embeddable}Paths} class. Carried only as a
 *             phantom marker for type-checked back-references; the
 *             runtime uses the inner path's segment string, not
 *             this parameter.
 * @author     Malcolm Rozé
 * @see        FilterPredicate
 * @see        ScalarPath
 * @see        RelationPath
 * @since      0.9.0
 */
@SuppressWarnings("PMD.AvoidFieldNameMatchingMethodName")
public final class EmbeddablePath<P> {

    /** Parameter name used in null-checks for inner-path arguments. */
    private static final String INNER = "inner";

    /** The dotted segment for this embeddable. */
    private final String segment;

    private EmbeddablePath(final String segment) {

        this.segment = segment;
    }

    /**
     * Creates an {@code EmbeddablePath} for the given segment.
     * Generated {@code {Entity}Paths} constants call this factory.
     *
     * @param  segment the property segment ({@code "address"}).
     * @param  <P>     the inner-paths type marker.
     * @return         the {@code EmbeddablePath} value.
     */
    public static <P> EmbeddablePath<P> of(final String segment) {

        Objects.requireNonNull(segment, "segment");

        if (segment.isBlank()) {

            throw new IllegalArgumentException("segment must not be blank");
        }
        return new EmbeddablePath<>(segment);
    }

    /**
     * Returns this embeddable's segment string.
     *
     * @return the segment.
     */
    public String segment() {

        return segment;
    }

    /**
     * Chains through to a scalar leaf inside the embeddable.
     *
     * @param  scalar the inner scalar path.
     * @param  <T>    the leaf Java type.
     * @return        a new {@link ScalarPath} targeting the
     *                inner leaf with this embeddable's segment
     *                prefix.
     */
    public <T> ScalarPath<T> through(final ScalarPath<T> scalar) {

        Objects.requireNonNull(scalar, "scalar");
        return scalar.prefixedWith(segment);
    }

    /**
     * Chains through to another embeddable inside this one.
     *
     * @param  inner the inner embeddable path.
     * @param  <Q>   the inner-paths type marker.
     * @return       a new {@code EmbeddablePath} targeting the
     *               inner embeddable with this segment prefix.
     */
    public <Q> EmbeddablePath<Q> through(final EmbeddablePath<Q> inner) {

        Objects.requireNonNull(inner, INNER);
        return new EmbeddablePath<>(segment + '.' + inner.segment);
    }

    /**
     * Chains through to a relationship inside this embeddable.
     *
     * @param  inner the inner relationship path.
     * @param  <Q>   the inner-paths type marker.
     * @return       a new {@code RelationPath} targeting the inner
     *               relationship with this segment prefix.
     */
    public <Q> RelationPath<Q> through(final RelationPath<Q> inner) {

        Objects.requireNonNull(inner, INNER);
        return inner.prefixedWith(segment);
    }
}
