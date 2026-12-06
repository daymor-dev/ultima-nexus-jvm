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

import java.util.List;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.JooqTablesPackage;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.PersistPhase;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Rejects {@code @OwnedBy} where the generated code would accept the declaration
 * and never apply it.
 *
 * <p>
 * Row ownership is enforced by the JPA, R2DBC, JDBC and jOOQ output adapters,
 * which narrow every read and every write — by id, in bulk, or by filter — to the
 * caller's rows. What remains refused is the handful of shapes those adapters
 * address rows through without that narrowing, so the entity would compile and
 * every caller the role matrix admits could read, change and remove every other
 * caller's rows. A security declaration that silently does nothing is worse than
 * none, so each such combination is refused at compile time instead:
 * </p>
 * <ul>
 * <li>a JPA entity with no generated DTO, whose repository is its own output port;</li>
 * <li>a JDBC or jOOQ entity whose owner is a relationship, or is reached through
 * one — those adapters compare the owner against a column of the entity's own
 * table;</li>
 * <li>a JDBC or jOOQ entity that is owned and declares a to-many relationship, or
 * that relates to an owned type through a surface that reads or links the related
 * rows by id alone; a plain to-one reference is accepted, because every write
 * checks that the caller may read the row it names.</li>
 * <li>a jOOQ entity, in the full pass, whose generated {@code Tables} class cannot be found — the owner
 * eraser is written against it, and an entity with no eraser would keep the owner's rows when the owner
 * is erased.</li>
 * <li>an entity serving its history or its files over HTTP without a by-id read: the trail and the file
 * routes read the row through it to narrow what they serve to the caller.</li>
 * </ul>
 *
 * {@snippet :
 *
 * boolean ok = OwnershipStorePrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    StackPreconditions
 * @since  0.9.0
 */
final class OwnershipStorePrecondition {

    /** The store names every JDBC and jOOQ diagnostic opens with. */
    private static final String SQL_STORES = "The JDBC and jOOQ output adapters ";

    /** The alternative every JDBC and jOOQ diagnostic closes with. */
    private static final String STORE_ALTERNATIVE
        = " Store the entity with JPA (@PersistJpa) or R2DBC (@PersistR2dbc), whose adapters narrow it.";

    private OwnershipStorePrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that an owned entity is stored where ownership is enforced, and
     * that no JDBC or jOOQ entity reaches another type's owned rows unnarrowed.
     *
     * @param  metadata    the resolved entity metadata.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when every row the entity's adapter
     *                     reaches is narrowed; {@code false} otherwise.
     */
    static
        boolean check(final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        final boolean sqlStore = metadata.adapterPlan().hasJdbcOutput() || metadata.adapterPlan().hasJooqOutput();
        boolean supported = !sqlStore || relatesToNoOwnedType(metadata, origin, environment);

        if (!metadata.owned()) {

            return supported;
        }

        supported &= publishedIsBoolean(metadata, origin, environment);
        supported &= OwnershipNamedSubjectsPrecondition.check(metadata, origin, environment);

        if (sqlStore) {

            supported &= ownerIsOwnColumn(metadata, origin, environment);
            supported &= declaresNoToManyRelationship(metadata, origin, environment);
        }

        // Without a generated DTO the JPA repository is itself the output port, so its by-id reads and its
        // merging save reach every row: there is no persistence adapter to narrow them.
        if (metadata.adapterPlan().hasJpaOutput() && metadata.naming().dtoTypology().isSame()) {

            environment.error("@OwnedBy on a JPA entity needs a generated DTO: add @GenerateDto. Without one the "
                + "repository itself serves every read and write by id, so a lookup would disclose another "
                + "caller's row and a create naming its id would replace it.", origin);
            supported = false;
        }

        return supported;
    }

    /**
     * Verifies that an owned entity whose audit trail is served over HTTP can scope it to the caller.
     *
     * <p>
     * The trail is keyed by identifier alone, so the generated history controller reads the row through the
     * entity's own by-identifier read, which narrows it to the caller, before it serves a revision. An entity
     * without that read cannot be asked, and its trail would reach every caller the role matrix admits.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  history     the entity's resolved {@code @History} configuration.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code false} when the entity is owned, serves its trail and has no by-id read.
     */
    static boolean checkHistory(
        final EntityMetadata metadata, final HistoryConfig history, final SourceElement origin,
        final SourceEnvironment environment) {

        if (!metadata.owned() || !history.enabled() || !history.exposed() || metadata.operations().hasFindById()) {

            return true;
        }
        environment.error("@History on an @OwnedBy entity serves the trail over HTTP only for rows the caller may "
            + "read, which it decides through the entity's own by-id read, and this entity has no FIND_BY_ID "
            + "operation. Add FIND_BY_ID to its operations, or set @History(exposed = false).", origin);
        return false;
    }

    /**
     * Verifies that an owned entity whose files are served over HTTP can scope them to the caller.
     *
     * <p>
     * The file routes name the row by identifier, so they read it through the entity's own by-identifier read,
     * which narrows it to the caller, before they list, serve, store or remove a file. An entity without that read
     * cannot be asked, and its files would reach every caller the role matrix admits.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  storeFiles  the entity's declared attachments.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code false} when the entity is owned, declares an attachment and has no by-id read.
     */
    static boolean checkStoreFiles(
        final EntityMetadata metadata, final StoreFileConfigs storeFiles, final SourceElement origin,
        final SourceEnvironment environment) {

        if (!metadata.owned() || !storeFiles.enabled() || metadata.operations().hasFindById()) {

            return true;
        }
        environment.error("@StoreFile on an @OwnedBy entity serves the files over HTTP only for rows the caller may "
            + "reach, which it decides through the entity's own by-id read, and this entity has no FIND_BY_ID "
            + "operation. Add FIND_BY_ID to its operations.", origin);
        return false;
    }

    /**
     * Verifies that an owned jOOQ entity has the generated {@code Tables} class its owner eraser is written
     * against.
     *
     * <p>
     * Only the full pass is checked: the schema-extraction pass withholds the jOOQ adapters because the
     * class does not exist yet.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code false} when the entity is owned, stored with jOOQ and no {@code Tables} class
     *                     resolves; {@code true} otherwise.
     */
    static boolean checkJooqTables(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        if (!metadata.owned()
            || !metadata.adapterPlan().hasJooqOutput()
            || !PersistPhase.from(environment.options()).emitsJooqAdapter()) {

            return true;
        }
        final String tables = JooqTablesPackage.resolve(environment.options(), metadata.packageName()) + ".Tables";

        if (environment.findType(tables).isPresent()) {

            return true;
        }
        final String message = "@OwnedBy on the jOOQ entity "
            + metadata.entitySimpleName()
            + " needs jOOQ's generated "
            + tables
            + " to write its owner eraser against, and no such class exists: without an eraser the owner's "
            + "rows would survive erasing the owner. Run the jOOQ code generator, or name the package of its "
            + "Tables class with the processor option "
            + JooqTablesPackage.OPTION
            + '.';
        environment.error(message, origin);
        return false;
    }

    private static boolean publishedIsBoolean(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        final String published = metadata.ownership().publishedProperty();

        if (published.isEmpty()) {

            return true;
        }

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.fieldName().equals(published)
                && !property.isRelationship()
                && (TypeName.BOOLEAN.equals(property.type()) || TypeName.BOOLEAN.box().equals(property.type()))) {

                return true;
            }
        }
        final String message = "@OwnedBy(publishedProperty = \""
            + published
            + "\") must name a boolean property declared on "
            + metadata.entitySimpleName()
            + " itself: the published flag is a column of the entity's own table that decides whether other "
            + "subjects may read the row.";
        environment.error(message, origin);
        return false;
    }

    private static boolean ownerIsOwnColumn(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        if (!metadata.ownerIsRelationship() && !metadata.ownership().reachesThroughRelationship()) {

            return true;
        }
        final String message = SQL_STORES
            + "compare a row's owner against a column of the entity's own table, but @OwnedBy(\""
            + metadata.ownership().ownerPath()
            + "\") names a relationship. Declare the owner as a scalar property of "
            + metadata.entitySimpleName()
            + '.'
            + STORE_ALTERNATIVE;
        environment.error(message, origin);
        return false;
    }

    private static boolean declaresNoToManyRelationship(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (property.isRelationship() && relationship != null && relationship.isCollection()) {

                final String message = SQL_STORES
                    + "read and link a to-many relationship by the owning row's id alone, so '"
                    + property.fieldName()
                    + "' would let a caller list and change the links of another caller's "
                    + metadata.entitySimpleName()
                    + " rows."
                    + STORE_ALTERNATIVE;
                environment.error(message, origin);
                return false;
            }
        }
        return true;
    }

    private static boolean relatesToNoOwnedType(
        final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        final List<PropertyDescriptor> checked = metadata.ownedTargetReferences();

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (property.isRelationship()
                && relationship != null
                && relationship.targetAccess().owned()
                && !property.fieldName().equals(metadata.ownership().through())
                && !(checked.contains(property) && storesTheReferenceOnly(relationship))) {

                final String message = SQL_STORES
                    + "read and reference a related row by its id alone, but '"
                    + property.fieldName()
                    + "' relates "
                    + metadata.entitySimpleName()
                    + " to "
                    + relationship.targetAccess().entityName()
                    + ", which declares @OwnedBy: a caller could read, or point at, another caller's rows through it."
                    + STORE_ALTERNATIVE;
                environment.error(message, origin);
                return false;
            }
        }
        return true;
    }

    // A to-one reference stored as an identifier is checked against the caller's read scope of the target on
    // every write; a surface that reads or links the related row by id alone is not.
    private static boolean storesTheReferenceOnly(final RelationshipDescriptor relationship) {

        return !relationship.find()
            && !relationship.count()
            && !relationship.exists()
            && !relationship.link()
            && !relationship.subResource();
    }
}
