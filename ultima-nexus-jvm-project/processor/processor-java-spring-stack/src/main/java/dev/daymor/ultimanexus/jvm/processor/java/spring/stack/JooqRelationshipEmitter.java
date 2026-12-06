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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.common.DomainShape;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * Emits the relationship half of a jOOQ persistence adapter.
 *
 * <p>
 * jOOQ has no association mapping, so every relationship an entity owns
 * becomes explicit SQL: a foreign-key column written alongside the
 * scalars, a join table rewritten after the row, and a fetch per
 * relationship to put them back on a row jOOQ has just mapped. Keeping
 * that here leaves the adapter generator to the CRUD surface it shares
 * with every other backend.
 * </p>
 *
 * {@snippet :
 *
 * JooqRelationshipEmitter emitter = new JooqRelationshipEmitter(metadata, tablesPackage);
 *
 * emitter.appendForeignKeySets(code, tableType, "model");
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqOutputAdapterGenerator
 * @see    JooqRelationship
 * @since  0.9.0
 */
final class JooqRelationshipEmitter {

    /** The injected {@code DSLContext} field name. */
    private static final String DSL_FIELD = "dsl";

    /** The check that a collection was supplied, which a {@code null} one was not. */
    private static final String NOT_SUPPLIED_CHECK = "if ($N.$L() != null)";

    /** The loop over the members a collection carries. */
    private static final String MEMBER_LOOP = "for (final $T related: $N.$L())";

    /** The local a member of the collection is read through. */
    private static final String RELATED_LOCAL = "related";

    /** The id column every generated table carries. */
    private static final String ID_COLUMN = "id";

    /** The entity whose relationships are emitted. */
    private final EntityMetadata metadata;

    /** The package holding the code generator's {@code Tables} class. */
    private final String tablesPackage;

    /** Emits the read half — the per-relationship fetches. */
    private final JooqHydrationEmitter hydrationEmitter;

    /**
     * Creates an emitter for one entity's relationships.
     *
     * @param entityMetadata the entity metadata.
     * @param tables         the package holding the {@code Tables} class.
     * @param tenancy        the tenant confinement of the entity's and its related tables.
     */
    JooqRelationshipEmitter(final EntityMetadata entityMetadata, final String tables, final JooqTenantScope tenancy) {

        this.metadata = entityMetadata;
        this.tablesPackage = tables;
        this.hydrationEmitter = new JooqHydrationEmitter(entityMetadata, tenancy);
    }

    /**
     * Returns the jOOQ {@code Tables} member of the entity's own table.
     *
     * @return the uppercase table member name.
     */
    private String tableConstantName() {

        return NamingConventions.toSnakeCase(metadata.entitySimpleName()).toUpperCase(Locale.ROOT);
    }

    /**
     * Returns the generated {@code Tables} class.
     *
     * @return the tables class name.
     */
    private ClassName tableConstant() {

        return ClassName.get(tablesPackage, "Tables");
    }

    /**
     * Returns the method that loads an entity's owned relationships.
     *
     * @param  entityType the generated entity type.
     * @param  tableType  the generated {@code Tables} class.
     * @return            the hydration method.
     */
    MethodSpec hydrateMethod(final ClassName entityType, final ClassName tableType) {

        return hydrationEmitter.hydrateMethod(entityType, tableType);
    }

    /**
     * Returns whether the entity owns any relationship, and therefore
     * needs a hydration step after jOOQ maps a row into it.
     *
     * @return whether a hydration method is emitted.
     */
    boolean hasOwnedRelationships() {

        return !JooqRelationship.ownedBy(metadata).isEmpty();
    }

    /**
     * Appends the join-table rewrite for every owned many-to-many
     * relationship: the owning row's existing links are deleted and the
     * collection's current members inserted.
     *
     * <p>
     * Delete-then-insert rather than a diff because the collection the
     * caller supplies is the whole desired membership, and jOOQ has no
     * change tracking to tell an added member from an untouched one. A
     * {@code null} collection means "not supplied" and leaves the
     * existing links alone, distinguishing it from an empty collection,
     * which clears them. The members are read off the domain model, of
     * which only their ids are used.
     * </p>
     *
     * @param code         the statement under construction.
     * @param idExpression the expression yielding the owning row's id.
     * @param source       the local the collection is read from.
     * @param scope        the reference checks, which refuse a member of another tenant.
     */
    void appendJoinTableWrites(
        final CodeBlock.Builder code, final String idExpression, final String source, final JooqReferenceScope scope) {

        for (final JooqRelationship relationship: joinTableRelationships()) {

            final ClassName joinTables = tableConstant();
            code.beginControlFlow(NOT_SUPPLIED_CHECK, source, modelAccessor(relationship));
            code.addStatement("$N.deleteFrom($T.$L).where($T.$L.$L.eq($L)).execute()", DSL_FIELD, joinTables,
                relationship.joinTableMember(), joinTables, relationship.joinTableMember(),
                relationship.ownerColumnMember(), idExpression);
            final String memberId = RelationalCollectionLinks.idAccessor(metadata, relationship.property(), false);
            code.beginControlFlow(MEMBER_LOOP,
                RelationalCollectionLinks.elementType(metadata, relationship.property(), false), source,
                modelAccessor(relationship));

            code.add(scope.memberCheck(relationship.property(), RELATED_LOCAL, memberId));
            code.addStatement("$N.insertInto($T.$L).set($T.$L.$L, $L).set($T.$L.$L, related.$L()).execute()", DSL_FIELD,
                joinTables, relationship.joinTableMember(), joinTables, relationship.joinTableMember(),
                relationship.ownerColumnMember(), idExpression, joinTables, relationship.joinTableMember(),
                relationship.targetColumnMember(), memberId);
            code.endControlFlow();
            code.endControlFlow();
        }

        for (final RelationalCollectionLinks.Link children: RelationalCollectionLinks.of(metadata)) {

            if (children.kind() == RelationalCollectionLinks.Kind.CHILDREN) {

                appendChildWrites(code, children, idExpression, source, scope);
            }
        }
    }

    /**
     * Appends the re-parenting of a {@code patchable} one-to-many's children: the owner's other children are
     * detached (their foreign key set to {@code NULL}, which a {@code NOT NULL} column refuses, failing the write and
     * leaving nothing stored), and the supplied ones attached. A {@code null} collection means "not supplied".
     *
     * @param code         the statement under construction.
     * @param children     the collection.
     * @param idExpression the expression yielding the owning row's id.
     * @param source       the local the collection is read from.
     * @param scope        the reference checks, which refuse a member of another tenant.
     */
    private void appendChildWrites(
        final CodeBlock.Builder code, final RelationalCollectionLinks.Link children, final String idExpression,
        final String source, final JooqReferenceScope scope) {

        final ClassName tables = tableConstant();
        final String table = children.table().toUpperCase(Locale.ROOT);
        final String foreignKey = children.ownerColumn().toUpperCase(Locale.ROOT);
        final String idsLocal = children.property().fieldName() + "Ids";
        code.beginControlFlow(NOT_SUPPLIED_CHECK, source, children.accessor());
        code.addStatement("final $T<$T> $N = new $T<>()", List.class, Object.class, idsLocal, ArrayList.class);
        code.beginControlFlow(MEMBER_LOOP, children.elementType(), source, children.accessor());

        code.add(scope.memberCheck(children.property(), RELATED_LOCAL, children.idAccessor()));
        code.addStatement("$N.add(related.$L())", idsLocal, children.idAccessor());
        code.endControlFlow();
        code.addStatement("$N.update($T.$L).setNull($T.$L.$L).where($T.$L.$L.eq($L)).and($T.$L.$L.notIn($N)).execute()",
            DSL_FIELD, tables, table, tables, table, foreignKey, tables, table, foreignKey, idExpression, tables, table,
            ID_COLUMN.toUpperCase(Locale.ROOT), idsLocal);
        code.addStatement("$N.update($T.$L).set($T.$L.$L, $L).where($T.$L.$L.in($N)).execute()", DSL_FIELD, tables,
            table, tables, table, foreignKey, idExpression, tables, table, ID_COLUMN.toUpperCase(Locale.ROOT),
            idsLocal);
        code.endControlFlow();
    }

    /**
     * Appends one {@code set} per owned to-one relationship, writing the
     * related row's id into the foreign-key column.
     *
     * <p>
     * The related row is read off the domain model rather than the mapped
     * entity: the entity mapper carries scalars, and asking it to also
     * rebuild a whole related object graph would walk every association
     * in reach. Only the id is needed here. It may be absent, so the read
     * is null-guarded — an optional association writes {@code null}.
     * </p>
     *
     * @param code      the statement under construction.
     * @param tableType the generated {@code Tables} class.
     * @param source    the local the values are read from.
     */
    void appendForeignKeySets(final CodeBlock.Builder code, final ClassName tableType, final String source) {

        for (final JooqRelationship relationship: toOneRelationships()) {

            final String accessor = modelAccessor(relationship);
            code.add("    .set($T.$L.$L, $N.$L() == null ? ($T) null : $N.$L().$L())\n", tableType, tableConstantName(),
                relationship.columnMember(), source, accessor, metadata.boxedIdType(), source, accessor, idAccessor());
        }
    }

    /**
     * Appends, for every to-one reference to an owned entity, the check that
     * the row it names is one the caller may read.
     *
     * @param code   the statement under construction.
     * @param scope  the emitter of the check.
     * @param source the local the references are read from.
     */
    void appendReadableReferenceChecks(
        final CodeBlock.Builder code, final JooqReferenceScope scope, final String source) {

        for (final JooqRelationship relationship: toOneRelationships()) {

            final String related = source + "." + modelAccessor(relationship) + "()";

            if (scope.covers(relationship.property())) {

                code.add(scope.check(relationship.property(), related, idAccessor()));
            }

            if (scope.tenantScoped(relationship.property())) {

                code.add(scope.tenantCheck(relationship.property(), related, idAccessor()));
            }
        }
    }

    /**
     * Returns the accessor reading a relationship off the domain model,
     * which may be a record or a bean.
     *
     * @param  relationship the relationship to read.
     * @return              the accessor name.
     */
    private String modelAccessor(final JooqRelationship relationship) {

        return GetterNames.toAccessorName(relationship.property().fieldName(), relationship.property().type(),
            DomainShape.of(metadata));
    }

    /**
     * Returns the accessor reading a related model's id, whose shape
     * follows the type the model actually holds.
     *
     * @return the id accessor name.
     */
    private String idAccessor() {

        final GetterNames.OwnerShape shape;

        if (generatesDomainModel()) {

            shape = DomainShape.of(metadata);
        } else {

            shape = GetterNames.OwnerShape.BEAN;
        }
        return GetterNames.toAccessorName(ID_COLUMN, metadata.boxedIdType(), shape);
    }

    /**
     * Returns whether the application generates a domain model distinct
     * from the persistence entity.
     *
     * @return whether a separate domain model exists.
     */
    private boolean generatesDomainModel() {

        return !metadata.naming()
            .dtoTypology()
            .domainTypeOr(metadata.entityTypeName())
            .equals(metadata.entityTypeName());
    }

    /**
     * Returns the owned to-one relationships, each contributing a
     * foreign-key column to the entity's own table.
     *
     * @return the to-one relationships, possibly empty.
     */
    private List<JooqRelationship> toOneRelationships() {

        return JooqRelationship.ownedBy(metadata).stream().filter(JooqRelationship::isToOne).toList();
    }

    /**
     * Returns the owned many-to-many relationships, each backed by a join
     * table the adapter rewrites on every save.
     *
     * @return the many-to-many relationships, possibly empty.
     */
    private List<JooqRelationship> joinTableRelationships() {

        return JooqRelationship.ownedBy(metadata).stream().filter(r -> !r.isToOne()).toList();
    }
}
