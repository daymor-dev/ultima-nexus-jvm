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

import java.util.List;

/**
 * Bidirectional-mapping metadata for a relational association.
 *
 * <p>
 * Carries the {@code mappedBy} attribute, the inverse-side
 * field name for back-references, and a flag capturing whether
 * the target entity uses soft-delete. The
 * {@code targetSoftDelete} flag lets backend extensions decide
 * whether to force eager fetching on to-one associations (some
 * backends, notably Hibernate 7 under issue HHH-17463, require
 * {@code FetchType.EAGER} when the target opts into their
 * {@code @SoftDelete} semantics).
 * </p>
 *
 * {@snippet :
 *
 * RelationshipMapping mapping = new RelationshipMapping(true, "company", "department", false);
 * }
 *
 * @param  bidirectional    whether the relationship is
 *                          bidirectional
 * @param  mappedBy         the {@code mappedBy} attribute value,
 *                          or empty for auto-derivation
 * @param  inverseFieldName the field name on the inverse side for
 *                          bidirectional relationships
 * @param  targetSoftDelete whether the target entity uses
 *                          {@code @SoftDelete}
 * @param  targetVersioned  whether the target entity is {@code versioned}, so the
 *                          mappers carrying it as a read-only reference know it
 *                          has an optimistic-lock version of its own
 * @param  versionedReach   the versioned entities this relationship reaches, the target itself included,
 *                          directly or through the relationships of the entities in between
 * @param  targetFilterable whether the target entity serves a filtered read ({@code @Queryable(filterable = true)}),
 *                          the read a filter reaching through the relationship asks of it on the stores that look
 *                          the related rows up
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record RelationshipMapping(
    boolean bidirectional, String mappedBy, String inverseFieldName, boolean targetSoftDelete, boolean targetVersioned,
    List<VersionedTarget> versionedReach, boolean targetFilterable) {

    /**
     * Creates the mapping, copying the reach.
     *
     * @param bidirectional    whether the relationship is bidirectional.
     * @param mappedBy         the {@code mappedBy} attribute value.
     * @param inverseFieldName the field name on the inverse side.
     * @param targetSoftDelete whether the target entity uses {@code @SoftDelete}.
     * @param targetVersioned  whether the target entity is versioned.
     * @param versionedReach   the versioned entities reached.
     * @param targetFilterable whether the target entity serves a filtered read.
     */
    public RelationshipMapping {

        versionedReach = List.copyOf(versionedReach);
    }

    /**
     * Creates the mapping of a relationship whose target serves no filtered read.
     *
     * @param bidirectional    whether the relationship is bidirectional.
     * @param mappedBy         the {@code mappedBy} attribute value.
     * @param inverseFieldName the field name on the inverse side.
     * @param targetSoftDelete whether the target entity uses {@code @SoftDelete}.
     * @param targetVersioned  whether the target entity is versioned.
     * @param versionedReach   the versioned entities reached.
     */
    public RelationshipMapping(
        final boolean bidirectional, final String mappedBy, final String inverseFieldName,
        final boolean targetSoftDelete, final boolean targetVersioned, final List<VersionedTarget> versionedReach) {

        this(bidirectional, mappedBy, inverseFieldName, targetSoftDelete, targetVersioned, versionedReach, false);
    }

    /**
     * Creates the mapping of a relationship that reaches no versioned entity beyond, at most, its target.
     *
     * @param bidirectional    whether the relationship is bidirectional.
     * @param mappedBy         the {@code mappedBy} attribute value.
     * @param inverseFieldName the field name on the inverse side.
     * @param targetSoftDelete whether the target entity uses {@code @SoftDelete}.
     * @param targetVersioned  whether the target entity is versioned.
     */
    public RelationshipMapping(
        final boolean bidirectional, final String mappedBy, final String inverseFieldName,
        final boolean targetSoftDelete, final boolean targetVersioned) {

        this(bidirectional, mappedBy, inverseFieldName, targetSoftDelete, targetVersioned, List.of());
    }

    /**
     * Creates the mapping of a relationship whose target is not versioned.
     *
     * @param bidirectional    whether the relationship is bidirectional.
     * @param mappedBy         the {@code mappedBy} attribute value.
     * @param inverseFieldName the field name on the inverse side.
     * @param targetSoftDelete whether the target entity uses {@code @SoftDelete}.
     */
    public RelationshipMapping(
        final boolean bidirectional, final String mappedBy, final String inverseFieldName,
        final boolean targetSoftDelete) {

        this(bidirectional, mappedBy, inverseFieldName, targetSoftDelete, false, List.of());
    }
}
