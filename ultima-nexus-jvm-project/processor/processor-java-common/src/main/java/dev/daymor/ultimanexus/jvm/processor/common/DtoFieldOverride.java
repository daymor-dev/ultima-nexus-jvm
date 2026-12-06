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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;

/**
 * Resolved view of a {@code @DtoField} annotation on a single
 * source field, in a form the {@code DtoMembershipResolver} can
 * consume without re-reading the annotation mirror.
 *
 * <p>
 * Empty {@code only} / {@code exclude} sets carry the meaning
 * &quot;the attribute was left at its default&quot; — the resolver
 * applies its auto-default rules in that case. Use
 * {@link #hasOnly()} and {@link #hasExclude()} to check whether
 * the attribute was explicitly supplied. Per the {@code @DtoField}
 * contract, an explicitly empty list on these attributes is
 * meaningless (it would mean &quot;include in no targets and
 * exclude from no targets&quot;), so collapsing the empty-vs-default
 * cases is safe.
 * </p>
 *
 * {@snippet :
 *
 * DtoFieldOverride override = new DtoFieldOverride(Set.of(), Set.of(), true, false);
 *
 * if (override.hasOnly()) {
 *
 *     // user supplied only=
 * }
 * }
 *
 * @param  only      explicit allow-list of targets, or empty when
 *                   the attribute was left at its default
 * @param  exclude   explicit deny-list of targets, or empty when
 *                   the attribute was left at its default
 * @param  readOnly  shorthand for {@code only = {RESPONSE, SINGLE}}
 * @param  writeOnly shorthand for {@code exclude = {RESPONSE}}
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record DtoFieldOverride(Set<DtoTarget> only, Set<DtoTarget> exclude, boolean readOnly, boolean writeOnly) {

    /** Sentinel override used when {@code @DtoField} is absent on a field. */
    public static final DtoFieldOverride ABSENT = new DtoFieldOverride(Set.of(), Set.of(), false, false);

    /**
     * Canonical constructor that defensively wraps the target sets
     * in order-preserving unmodifiable views.
     *
     * @param only      the allow-list, possibly empty
     * @param exclude   the deny-list, possibly empty
     * @param readOnly  the read-only shorthand
     * @param writeOnly the write-only shorthand
     */
    public DtoFieldOverride {

        only = freeze(only);
        exclude = freeze(exclude);
    }

    private static Set<DtoTarget> freeze(final Set<DtoTarget> source) {

        if (source.isEmpty()) {

            return Set.of();
        }
        return Collections.unmodifiableSet(EnumSet.copyOf(source));
    }

    /**
     * Returns whether the {@code only} attribute was explicitly
     * supplied (non-empty).
     *
     * @return {@code true} if the user passed an {@code only=}
     *         non-default value
     */
    public boolean hasOnly() {

        return !only.isEmpty();
    }

    /**
     * Returns the {@code only} allow-list — always an unmodifiable
     * view since the canonical constructor freezes it.
     *
     * @return the {@code only} set
     */
    @Override
    public Set<DtoTarget> only() {

        return Collections.unmodifiableSet(only);
    }

    /**
     * Returns the {@code exclude} deny-list — always an unmodifiable
     * view since the canonical constructor freezes it.
     *
     * @return the {@code exclude} set
     */
    @Override
    public Set<DtoTarget> exclude() {

        return Collections.unmodifiableSet(exclude);
    }

    /**
     * Returns whether the {@code exclude} attribute was explicitly
     * supplied (non-empty).
     *
     * @return {@code true} if the user passed an {@code exclude=}
     *         non-default value
     */
    public boolean hasExclude() {

        return !exclude.isEmpty();
    }

    /**
     * Returns whether the override is effectively absent (the
     * default {@code @DtoField} produces this).
     *
     * @return {@code true} if every attribute is at its default
     */
    public boolean isAbsent() {

        return !hasOnly() && !hasExclude() && !readOnly && !writeOnly;
    }
}
