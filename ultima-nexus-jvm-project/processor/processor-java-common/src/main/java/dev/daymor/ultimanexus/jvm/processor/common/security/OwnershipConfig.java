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

package dev.daymor.ultimanexus.jvm.processor.common.security;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.SqlIdentifiers;

/**
 * Resolved per-entity row-ownership configuration read from
 * {@code @OwnedBy}.
 *
 * <p>
 * Drives the owner conjunct the generated stack adds to every filtered query
 * and every lookup by id. Returns {@link #none()} when the annotation is
 * absent, and every generator then emits exactly what it emitted before the
 * capability existed.
 * </p>
 *
 * <p>
 * {@link #ownerPath()} is the raw property path the user declared, which may
 * reach through one relationship ({@code "account.id"}). The generators
 * resolve it against the entity's properties; it is kept raw here so a bad
 * path is reported once, against the declaration, rather than by each
 * generator in turn.
 * </p>
 *
 * {@snippet :
 * OwnershipConfig ownership = SourceOwnershipConfigReader.read(sourceType);
 *
 * if (ownership.enabled()) {
 *
 *     // add the owner conjunct to every generated query
 * }
 * }
 *
 * @param  enabled           whether {@code @OwnedBy} is present. When
 *                           {@code false} every other component is meaningless.
 * @param  ownerPath         the declared owner property path.
 * @param  sharedRoles       the roles permitted to write a row no subject owns;
 *                           empty when no subject may.
 * @param  sharedReadable    whether a row with no owner is readable.
 * @param  publishedProperty the boolean property publishing a row to other
 *                           subjects; empty when rows cannot be published.
 * @param  through           the to-one property reaching the owned parent when
 *                           the entity declares {@code @OwnedThrough}; empty
 *                           for an entity owned directly. Such an entity has
 *                           no owner, shared or published member of its own.
 * @param  alsoReadableBy    the entity's own property naming a second subject
 *                           that may read the row and drive its transitions;
 *                           empty when the row has one party.
 * @param  readGrants        the grants other entities' rows give subjects read
 *                           access with; empty when there are none.
 * @author                   Malcolm Rozé
 * @see                      SourceOwnershipConfigReader
 * @see                      dev.daymor.ultimanexus.jvm.annotation.OwnedBy
 * @see                      dev.daymor.ultimanexus.jvm.annotation.OwnedThrough
 * @since                    0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record OwnershipConfig(
    boolean enabled, String ownerPath, List<String> sharedRoles, boolean sharedReadable, String publishedProperty,
    String through, String alsoReadableBy, List<ReadGrantConfig> readGrants) {

    /** The shared absent configuration, for an entity declaring no ownership. */
    private static final OwnershipConfig NOT_OWNED = new OwnershipConfig(false, "", List.of(), true, "", "");

    /** Separates the segments of a dotted owner path. */
    private static final String PATH_SEPARATOR = ".";

    /** The suffix a relationship's foreign-key column carries. */
    private static final String FOREIGN_KEY_SUFFIX = "_id";

    /** The one segment past a relationship that needs no join, being the foreign key itself. */
    private static final String ID_SEGMENT = "id";

    /**
     * Canonical constructor applying an order-preserving defensive copy of the
     * shared roles.
     *
     * @param enabled           whether {@code @OwnedBy} is present.
     * @param ownerPath         the declared owner property path.
     * @param sharedRoles       the roles permitted to write an unowned row.
     * @param sharedReadable    whether an unowned row is readable.
     * @param publishedProperty the boolean property publishing a row, empty
     *                          when rows cannot be published.
     * @param through           the to-one property reaching the owned parent,
     *                          empty for an entity owned directly.
     */
    public OwnershipConfig {

        Objects.requireNonNull(ownerPath, "ownerPath");
        Objects.requireNonNull(through, "through");
        Objects.requireNonNull(publishedProperty, "publishedProperty");
        Objects.requireNonNull(sharedRoles, "sharedRoles");
        Objects.requireNonNull(alsoReadableBy, "alsoReadableBy");
        sharedRoles = Collections.unmodifiableList(new ArrayList<>(sharedRoles));
        readGrants = List.copyOf(readGrants);
    }

    /**
     * Creates a configuration with neither a second subject nor read grants.
     *
     * @param enabled           whether {@code @OwnedBy} is present.
     * @param ownerPath         the declared owner property path.
     * @param sharedRoles       the roles permitted to write an unowned row.
     * @param sharedReadable    whether an unowned row is readable.
     * @param publishedProperty the published-flag property, empty when none.
     * @param through           the to-one property reaching the owned parent, empty when owned directly.
     */
    public OwnershipConfig(
        final boolean enabled, final String ownerPath, final List<String> sharedRoles, final boolean sharedReadable,
        final String publishedProperty, final String through) {

        this(enabled, ownerPath, sharedRoles, sharedReadable, publishedProperty, through, "", List.of());
    }

    /**
     * Returns the configuration of an entity owned through its parent.
     *
     * {@snippet :
     *
     * OwnershipConfig ownership = OwnershipConfig.throughParent("playlist");
     * }
     *
     * @param  through the to-one property reaching the owned parent.
     * @return         the configuration, enabled and carrying no owner of its own.
     */
    public static OwnershipConfig throughParent(final String through) {

        return new OwnershipConfig(true, "", List.of(), true, "", through);
    }

    /**
     * Whether the entity is owned through a parent rather than by a property of
     * its own.
     *
     * @return {@code true} when the entity declares {@code @OwnedThrough}.
     */
    public boolean derived() {

        return !through.isEmpty();
    }

    /**
     * Returns the configuration used when the entity declares no ownership.
     *
     * @return the absent configuration, never {@code null}.
     */
    public static OwnershipConfig none() {

        return NOT_OWNED;
    }

    /**
     * Returns the first segment of the owner path, which is the entity's own
     * property.
     *
     * <p>
     * {@code "account.id"} and {@code "account"} both name the {@code account}
     * property; the difference is only which column the comparison lands on.
     * </p>
     *
     * @return the owning property's name, empty when ownership is absent.
     */
    public String ownerProperty() {

        final int separator = ownerPath.indexOf(PATH_SEPARATOR);

        if (separator < 0) {

            return ownerPath;
        }
        return ownerPath.substring(0, separator);
    }

    /**
     * Whether the owner path reaches through a relationship rather than
     * naming a scalar on the entity itself.
     *
     * @return {@code true} when the path is dotted.
     */
    public boolean reachesThroughRelationship() {

        return ownerPath.contains(PATH_SEPARATOR);
    }

    /**
     * Whether a subject may write a row no subject owns.
     *
     * @return {@code true} when at least one role may write a shared row.
     */
    public boolean hasSharedWriters() {

        return !sharedRoles.isEmpty();
    }

    /**
     * Whether the entity names a second subject besides its owner.
     *
     * @return {@code true} when {@code alsoReadableBy} is declared.
     */
    public boolean twoParty() {

        return !alsoReadableBy.isEmpty();
    }

    /**
     * Whether other entities' rows can grant a subject read access to this one.
     *
     * @return {@code true} when at least one read grant is declared.
     */
    public boolean grantsReads() {

        return !readGrants.isEmpty();
    }

    /**
     * Whether a read grant opens a preview of the row before it opens the row.
     *
     * @return {@code true} when a grant declares preview values or fields.
     */
    public boolean hasPreview() {

        return readGrants.stream().anyMatch(ReadGrantConfig::previews);
    }

    /**
     * The properties a preview exposes, as declared on the first grant that has a preview.
     *
     * @return the previewed properties, empty when no grant declares a preview.
     */
    public List<String> previewFields() {

        return readGrants.stream()
            .filter(ReadGrantConfig::previews)
            .map(ReadGrantConfig::previewFields)
            .findFirst()
            .orElse(List.of());
    }

    /**
     * Whether an owner can publish a row to other subjects.
     *
     * @return {@code true} when a published-flag property is declared.
     */
    public boolean publishable() {

        return !publishedProperty.isEmpty();
    }

    /**
     * The column a relational backend reads the published flag from.
     *
     * <p>
     * The flag is a scalar of the entity's own table, so it lands on its own
     * column, quoted exactly as the schema declared it like a scalar owner.
     * </p>
     *
     * @return the column name, empty when rows cannot be published.
     */
    public String publishedColumn() {

        if (!publishable()) {

            return publishedProperty;
        }

        return SqlIdentifiers.quoteForDdl(publishedProperty);
    }

    /**
     * Whether the named owning property is a to-one relationship.
     *
     * <p>
     * Shared by the entity metadata and by the processor's own precondition,
     * which runs before that metadata exists — two copies of this predicate
     * could disagree about which column an owner predicate narrows on, and the
     * narrower one would silently under-enforce.
     * </p>
     *
     * @param  properties the entity's resolved properties.
     * @param  owner      the owning property's name, possibly empty.
     * @return            {@code true} when the property is a to-one
     *                    relationship.
     */
    public static boolean ownerIsRelationship(final List<PropertyDescriptor> properties, final String owner) {

        return !owner.isEmpty()
            && properties.stream()
                .anyMatch(property -> property.fieldName().equals(owner)
                    && property.isRelationship()
                    && property.relationship() != null
                    && property.relationship().isToOne());
    }

    /**
     * The column a relational backend compares the owner against.
     *
     * <p>
     * A relationship owner lands on its foreign-key column rather than on the
     * property name, because a relationship field is not a column: declaring
     * {@code @OwnedBy("account")} must narrow on {@code account_id}, which is
     * what the migration creates. A scalar owner keeps its own column.
     * </p>
     *
     * <p>
     * Derived from the owning property only, so a path reaching past the
     * relationship is ignored here — {@link #narrowableWithoutJoin(boolean)} is what
     * decides whether such a path can be enforced at all.
     * </p>
     *
     * @param  ownerIsRelationship whether the owning property is a to-one
     *                             relationship.
     * @return                     the column name, empty when ownership is
     *                             absent.
     */
    public String ownerColumn(final boolean ownerIsRelationship) {

        final String property = ownerProperty();

        if (property.isEmpty()) {

            return property;
        }

        if (!ownerIsRelationship) {

            // Quoted exactly as the schema declared it: "owner" is a reserved word, and an unquoted
            // predicate on a quoted column silently matches nothing rather than failing.
            return SqlIdentifiers.quoteForDdl(property);
        }

        return SqlIdentifiers.quoteForDdl(property.toLowerCase(Locale.ROOT) + FOREIGN_KEY_SUFFIX);
    }

    /**
     * The column holding the second subject, named the way the owner column is.
     *
     * @param  partyIsRelationship whether the second-subject property is a to-one relationship.
     * @return                     the column, empty when the entity has no second subject.
     */
    public String partyColumn(final boolean partyIsRelationship) {

        if (alsoReadableBy.isEmpty()) {

            return alsoReadableBy;
        }

        if (!partyIsRelationship) {

            return SqlIdentifiers.quoteForDdl(alsoReadableBy);
        }

        return SqlIdentifiers.quoteForDdl(alsoReadableBy.toLowerCase(Locale.ROOT) + FOREIGN_KEY_SUFFIX);
    }

    /**
     * Whether the declaration can be enforced by comparing a single column.
     *
     * <p>
     * A dotted path that reaches past a to-one relationship names a column on
     * the related table, so narrowing it needs a join. Backends that emit no
     * join cannot enforce it, and a declared-but-unenforced owner predicate
     * discloses every row — so they reject it instead.
     * </p>
     *
     * <p>
     * A dotted path whose owning property is a plain scalar is still
     * narrowable: the extra segments name nothing the query has to reach, and
     * {@code "account.id"} on a relationship resolves to the same foreign-key
     * column the relationship itself carries.
     * </p>
     *
     * @param  ownerIsRelationship whether the owning property is a to-one
     *                             relationship.
     * @return                     {@code true} when one column suffices.
     */
    public boolean narrowableWithoutJoin(final boolean ownerIsRelationship) {

        if (!enabled || !reachesThroughRelationship() || !ownerIsRelationship) {

            return true;
        }

        // The foreign key already holds the related row's id, so "account.id" needs no join; any
        // other segment names a column that only a join could reach.
        return ID_SEGMENT.equals(ownerPath.substring(ownerPath.indexOf(PATH_SEPARATOR) + 1));
    }

    /**
     * A grant that makes an owned row readable by the subject another entity's
     * row names, as declared on {@code @OwnedBy(readableVia = @ReadGrant(..))}.
     *
     * @param entity          the fully qualified name of the grant entity.
     * @param targetProperty  the grant entity's property pointing at the owned row.
     * @param subjectProperty the grant entity's property naming the subject.
     * @param whenProperty    the grant entity's condition property, empty when unconditional.
     * @param whenValues      the values of the condition property under which the grant holds.
     * @param previewValues   the values of the condition property under which the subject reads the preview only.
     * @param previewFields   the owned entity's properties the preview exposes.
     */
    public record ReadGrantConfig(
        String entity, String targetProperty, String subjectProperty, String whenProperty, List<String> whenValues,
        List<String> previewValues, List<String> previewFields) {

        /**
         * Canonical constructor copying the values.
         *
         * @param entity          the grant entity's fully qualified name.
         * @param targetProperty  the property pointing at the owned row.
         * @param subjectProperty the property naming the subject.
         * @param whenProperty    the condition property, empty when unconditional.
         * @param whenValues      the values under which the grant holds.
         * @param previewValues   the values under which only the preview is readable.
         * @param previewFields   the properties of the owned entity the preview exposes.
         */
        public ReadGrantConfig {

            Objects.requireNonNull(entity, "entity");
            Objects.requireNonNull(targetProperty, "targetProperty");
            Objects.requireNonNull(subjectProperty, "subjectProperty");
            Objects.requireNonNull(whenProperty, "whenProperty");
            whenValues = List.copyOf(whenValues);
            previewValues = List.copyOf(previewValues);
            previewFields = List.copyOf(previewFields);
        }

        /**
         * Whether the grant opens a preview before it opens the row.
         *
         * @return {@code true} when preview values or fields are declared.
         */
        public boolean previews() {

            return !previewValues.isEmpty() || !previewFields.isEmpty();
        }
    }
}
