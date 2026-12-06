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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * What it takes to act on the related type's rows from the other side of a
 * relationship: whether they are owned, how they are narrowed, and who may change
 * them.
 *
 * <p>
 * A link surface reads and writes the related type's rows: listing a track's tags
 * returns tag rows, and linking a tag to a track changes how that tag is used. When
 * the related type declares row ownership, those rows are narrowed exactly as its
 * own endpoints narrow them — so the side generating the link needs the related
 * entity's name, which keys its ownership policy, the column its owner is stored in,
 * and the roles its own endpoints admit to write, which linking one of its rows
 * requires too.
 * </p>
 *
 * {@snippet :
 *
 * TargetAccess tags = new TargetAccess("Tag", "\"owner\"", "", List.of("LISTENER"), false);
 *
 * boolean narrowed = tags.owned(); // true
 * }
 *
 * @param  entityName      the related entity's simple name, empty when it is not
 *                         owned.
 * @param  ownerColumn     the column its owner is stored in, empty when it is not
 *                         owned.
 * @param  publishedColumn the column holding its published flag, empty when
 *                         its rows cannot be published.
 * @param  writeRoles      the roles the related type admits to write its rows, empty
 *                         when it declares none.
 * @param  derived         whether the related type is owned through a parent of
 *                         its own ({@code @OwnedThrough}) rather than directly,
 *                         in which case it has no owner column of its own.
 * @param  partyColumn     the column holding its second subject ({@code alsoReadableBy}),
 *                         empty when it has none.
 * @param  tenantScoped    whether the related type's rows belong to a tenant ({@code @TenantScoped}), so a
 *                         reference to one, or a link to one, must name a row of the caller's tenant.
 * @author                 Malcolm Rozé
 * @see                    RelationshipDescriptor#targetAccess()
 * @since                  0.9.0
 */
public record TargetAccess(
    String entityName, String ownerColumn, String publishedColumn, List<String> writeRoles, boolean derived,
    String partyColumn, boolean tenantScoped) {

    /** A related type that declares no ownership. */
    public static final TargetAccess NONE = new TargetAccess("", "", "", List.of(), false);

    /**
     * Creates the access of a target without a second subject.
     *
     * @param entityName      the target entity's simple name, empty for none.
     * @param ownerColumn     the target's owner column.
     * @param publishedColumn the target's published column, empty when it cannot be published.
     * @param writeRoles      the roles permitted to write the target.
     * @param derived         whether the target inherits its ownership from a parent.
     */
    public TargetAccess(
        final String entityName, final String ownerColumn, final String publishedColumn, final List<String> writeRoles,
        final boolean derived) {

        this(entityName, ownerColumn, publishedColumn, writeRoles, derived, "", false);
    }

    /**
     * Creates the access of a target whose rows belong to no tenant.
     *
     * @param entityName      the target entity's simple name, empty for none.
     * @param ownerColumn     the target's owner column.
     * @param publishedColumn the target's published column, empty when it cannot be published.
     * @param writeRoles      the roles permitted to write the target.
     * @param derived         whether the target inherits its ownership from a parent.
     * @param partyColumn     the target's second-subject column, empty for none.
     */
    public TargetAccess(
        final String entityName, final String ownerColumn, final String publishedColumn, final List<String> writeRoles,
        final boolean derived, final String partyColumn) {

        this(entityName, ownerColumn, publishedColumn, writeRoles, derived, partyColumn, false);
    }

    /**
     * Canonical constructor rejecting a missing name or column and copying the
     * roles in order.
     *
     * @param entityName      the related entity's simple name.
     * @param ownerColumn     the column its owner is stored in.
     * @param publishedColumn the column holding its published flag.
     * @param writeRoles      the roles the related type admits to write its rows.
     * @param derived         whether the related type is owned through a parent.
     * @param partyColumn     the column holding its second subject.
     * @param tenantScoped    whether the related type's rows belong to a tenant.
     */
    public TargetAccess {

        Objects.requireNonNull(entityName, "entityName");
        Objects.requireNonNull(ownerColumn, "ownerColumn");
        Objects.requireNonNull(publishedColumn, "publishedColumn");
        Objects.requireNonNull(partyColumn, "partyColumn");
        writeRoles = Collections.unmodifiableList(new ArrayList<>(Objects.requireNonNull(writeRoles, "writeRoles")));
    }

    /**
     * Returns whether the related type's rows are owned by a column of their own.
     *
     * @return whether they are narrowed to the caller by an owner column.
     */
    public boolean owned() {

        return !entityName.isEmpty() && !derived;
    }

    /**
     * Returns this access knowing whether the related type's rows belong to a tenant.
     *
     * {@snippet :
     *
     * TargetAccess tickets = TargetAccess.NONE.withTenantScoped(true);
     * }
     *
     * @param  scoped whether the related type is {@code @TenantScoped}.
     * @return        the access carrying it.
     */
    public TargetAccess withTenantScoped(final boolean scoped) {

        return new TargetAccess(entityName, ownerColumn, publishedColumn, writeRoles, derived, partyColumn, scoped);
    }

    /**
     * Returns whether the related type inherits its ownership from a parent.
     *
     * @return whether the related type declares {@code @OwnedThrough}.
     */
    public boolean ownedThroughParent() {

        return derived;
    }
}
