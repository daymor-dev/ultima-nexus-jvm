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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.Locale;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ForeignKeyColumns;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.StoreClassNames;

/**
 * Writes the relationships of a seeded row straight into a relational store, for the generated suites whose seed is
 * a graph of related rows (the relationship traversal, the HATEOAS relationship link and the relationship patch
 * suites).
 *
 * <p>
 * A JPA entity is related by handing the builder the related object, and the entity manager writes the key. The
 * other relational stores keep a reference as a column or a join-table row the row object does not write, so each
 * is reached its own way:
 * </p>
 * <ul>
 * <li>Spring Data JDBC holds a to-one as an {@code AggregateReference} of the related row's id, set on the
 * builder;</li>
 * <li>Spring Data R2DBC holds the related entity on the builder and derives the key column from its id;</li>
 * <li>jOOQ maps scalar columns only, so the key is written as an explicit column of the insert;</li>
 * <li>a many-to-many (or an inverse collection's child key) is a join-table row, inserted with the store's own SQL
 * handle: the named-parameter operations of JDBC, the {@code DatabaseClient} of R2DBC, the {@code DSLContext} of
 * jOOQ.</li>
 * </ul>
 *
 * <p>
 * Names follow the generated migration: the join table is {@code <owner>_<target>} with {@code <owner>_id} and
 * {@code <target>_id} columns, a to-one key is {@code <field>_id}.
 * </p>
 *
 * {@snippet :
 * FtStoreSeeding.Row owner = FtRelationSeeding.referencing(store, property, CodeBlock.of("anOwner()"), "target");
 * FtStoreSeeding.storeAs(method, store, "owner", owner);
 * FtRelationSeeding.link(method, store, join, "owner", "target");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FtRelationSeeding {

    /** The autowired named-parameter operations a JDBC suite runs its own SQL through. */
    static final String JDBC_OPERATIONS_FIELD = "jdbcOperations";

    /** The {@code AggregateReference} Spring Data JDBC holds a to-one as. */
    private static final ClassName AGGREGATE_REFERENCE
        = ClassName.get("org.springframework.data.jdbc.core.mapping", "AggregateReference");

    /** The jOOQ {@code DSL} entry point. */
    private static final ClassName DSL = ClassName.get("org.jooq.impl", "DSL");

    /** The {@code java.util.Map} a named-parameter statement binds its values from. */
    private static final ClassName MAP = ClassName.get("java.util", "Map");

    /** The expression reading a stored row's id. */
    private static final String ID_OF = "$N.getId()";

    /** The named parameter holding the owning side of a join row. */
    private static final String OWNER_PARAM = "owner";

    /** The named parameter holding the related side of a join row. */
    private static final String TARGET_PARAM = "target";

    private FtRelationSeeding() {

        // Not instantiable
    }

    /**
     * Returns whether the entity is kept in a store a suite can write related rows into: JPA, Spring Data JDBC,
     * jOOQ or R2DBC.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the related rows can be seeded directly.
     */
    static boolean seedable(final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();
        return plan.hasJpaOutput() || plan.hasJdbcOutput() || plan.hasJooqOutput() || plan.hasR2dbcOutput();
    }

    /**
     * Returns whether a relationship suite seeds rows of the entities the entity relates to, which the suite then
     * has to empty itself because only the entity's own table is emptied between tests.
     *
     * @param  metadata    the entity metadata.
     * @param  flags       the resolved surface flags.
     * @param  queryConfig the resolved query block.
     * @param  plans       the read-side plans.
     * @return             {@code true} when a relationship suite seeds a relational entity's related rows.
     */
    static boolean cleansRelatedRows(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig,
        final ReadSidePlans plans) {

        return !metadata.adapterPlan().hasJpaOutput()
            && (RelationshipTraversalAccessMethods.applies(metadata, flags, queryConfig, plans.relations())
                || RelationshipPatchAccessMethods.applies(metadata, flags)
                || HateoasRelationshipLinkAccessMethods.applies(metadata, flags, plans.relations().hateoasRelLink()));
    }

    /**
     * Returns whether a Spring Data JDBC suite has to run its own SQL: the entity relates to a collection, whose
     * join rows (or children) no aggregate template writes or counts.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the suite autowires the named-parameter operations.
     */
    static boolean needsJdbcOperations(final EntityMetadata metadata) {

        return metadata.adapterPlan().hasJdbcOutput()
            && !metadata.adapterPlan().hasJpaOutput()
            && metadata.properties()
                .stream()
                .anyMatch(property -> property.isRelationship() && property.relationship().isCollection());
    }

    /**
     * Adds the named-parameter operations a Spring Data JDBC suite runs its join-row SQL through, when it needs
     * them.
     *
     * @param typeBuilder the test class under construction.
     * @param metadata    the entity metadata.
     */
    static void addJdbcOperations(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        if (needsJdbcOperations(metadata)) {

            typeBuilder.addField(FieldSpec.builder(StoreClassNames.NAMED_JDBC, JDBC_OPERATIONS_FIELD, Modifier.PRIVATE)
                .addAnnotation(SpringTestClassNames.AUTOWIRED)
                .build());
        }
    }

    /**
     * Returns a row of the entity holding a to-one reference to a stored row.
     *
     * @param  store     the store the rows are written into.
     * @param  owner     the entity metadata of the row holding the reference.
     * @param  reference the to-one property.
     * @param  row       the expression building the row, an instance of the stored entity type.
     * @param  target    the local variable holding the stored row the reference points at.
     * @return           the row, referencing the target in the way the store keeps a reference.
     */
    static FtStoreSeeding.Row referencing(
        final FtStoreSeeding.Store store, final EntityMetadata owner, final PropertyDescriptor reference,
        final CodeBlock row, final String target) {

        return reference(store, FtStoreSeeding.Row.of(owner, row), reference.fieldName(),
            ForeignKeyColumns.of(reference), row, target);
    }

    /**
     * Returns a row of the entity a relationship points at, holding the back reference to the stored owner: the
     * child of an inverse (one-to-many) collection.
     *
     * @param  store        the store the rows are written into.
     * @param  relationship the owner's inverse collection.
     * @param  row          the expression building the child row.
     * @param  owner        the local variable holding the stored owner row.
     * @return              the child row, referencing the owner.
     */
    static FtStoreSeeding.Row childOf(
        final FtStoreSeeding.Store store, final RelationshipDescriptor relationship, final CodeBlock row,
        final String owner) {

        final String field = relationship.mappedBy();
        return reference(store, FtStoreSeeding.Row.target(relationship, row), field, ForeignKeyColumns.of(field, ""),
            row, owner);
    }

    private static FtStoreSeeding.Row reference(
        final FtStoreSeeding.Store store, final FtStoreSeeding.Row base, final String field, final String column,
        final CodeBlock row, final String referenced) {

        final CodeBlock reference = switch (store.kind()) {

            case JDBC -> CodeBlock.of("$T.to($L)", AGGREGATE_REFERENCE, CodeBlock.of(ID_OF, referenced));
            case JPA, R2DBC -> CodeBlock.of("$N", referenced);
            case JOOQ -> null;
        };

        if (reference == null) {

            return base.withForeignKey(
                new FtStoreSeeding.ForeignKey(column.toUpperCase(Locale.ROOT), CodeBlock.of(ID_OF, referenced)));
        }
        return new FtStoreSeeding.Row(CodeBlock.of("$L.toBuilder().$N($L).build()", row, field, reference),
            base.simpleName(), base.softDeleting(), base.tenantScoped(), base.assignsId());
    }

    /**
     * Adds the statement writing the join row linking two stored rows.
     *
     * @param method the method under construction.
     * @param store  the store the rows are written into.
     * @param links  the join table.
     * @param owner  the local variable holding the stored owner.
     * @param target the local variable holding the stored target.
     */
    static void link(
        final MethodSpec.Builder method, final FtStoreSeeding.Store store, final Links links, final String owner,
        final String target) {

        final String sql = "INSERT INTO "
            + links.table()
            + " ("
            + links.owner()
            + ", "
            + links.target()
            + ") VALUES (:"
            + OWNER_PARAM
            + ", :"
            + TARGET_PARAM
            + ')';

        switch (store.kind()) {

            case JDBC -> method.addStatement("$N.update($S, $T.of($S, $L, $S, $L))", JDBC_OPERATIONS_FIELD, sql, MAP,
                OWNER_PARAM, CodeBlock.of(ID_OF, owner), TARGET_PARAM, CodeBlock.of(ID_OF, target));
            case R2DBC -> method.addStatement(
                "r2dbcTemplate.getDatabaseClient().sql($S).bind($S, $L).bind($S, $L).fetch().rowsUpdated().block()",
                sql, OWNER_PARAM, CodeBlock.of(ID_OF, owner), TARGET_PARAM, CodeBlock.of(ID_OF, target));
            case JOOQ -> method.addStatement("$N.insertInto($T.table($T.name($S)), $L, $L).values($L, $L).execute()",
                JooqTestFields.DSL_FIELD, DSL, DSL, links.table(), column(links.owner(), links.idType()),
                column(links.target(), links.idType()), CodeBlock.of(ID_OF, owner), CodeBlock.of(ID_OF, target));
            default -> throw new IllegalStateException("A JPA link is written through the owner's collection");
        }
    }

    /**
     * Returns the expression counting the links of one owner, as a {@code long}.
     *
     * @param  store   the store the rows are written into.
     * @param  links   the join table, or the child table.
     * @param  ownerId an expression of the owner's id.
     * @return         the expression.
     */
    static CodeBlock countOf(final FtStoreSeeding.Store store, final Links links, final CodeBlock ownerId) {

        final String sql = "SELECT COUNT(*) FROM " + links.table() + " WHERE " + links.owner() + " = :" + OWNER_PARAM;

        return switch (store.kind()) {

            case JDBC -> CodeBlock.of("$T.requireNonNull($N.queryForObject($S, $T.of($S, $L), $T.class))",
                SpringTestClassNames.OBJECTS, JDBC_OPERATIONS_FIELD, sql, MAP, OWNER_PARAM, ownerId, Long.class);
            case R2DBC -> CodeBlock.of(
                "$T.requireNonNull(r2dbcTemplate.getDatabaseClient().sql($S).bind($S, $L)"
                    + ".map(row -> row.get(0, $T.class)).one().block())",
                SpringTestClassNames.OBJECTS, sql, OWNER_PARAM, ownerId, Long.class);
            case JOOQ -> CodeBlock.of("(long) $N.fetchCount($T.table($T.name($S)), $L.eq($L))",
                JooqTestFields.DSL_FIELD, DSL, DSL, links.table(), column(links.owner(), links.idType()), ownerId);
            case JPA -> throw new IllegalStateException("A JPA collection is counted through its owner");
        };
    }

    private static CodeBlock column(final String name, final TypeName idType) {

        return CodeBlock.of("$T.field($T.name($S), $T.class)", DSL, DSL, name, idType);
    }

    /**
     * The table and columns a collection relationship is stored in.
     *
     * @param table  the table holding one row per link, or per child.
     * @param owner  the column holding the owning row's id.
     * @param target the column holding the related row's id, empty for a child table.
     * @param idType the type of the owning row's id.
     */
    record Links(String table, String owner, String target, TypeName idType) {

        /**
         * The links of a many-to-many: one join-table row per pair.
         *
         * @param  metadata     the owner's metadata.
         * @param  relationship the many-to-many.
         * @return              the join table.
         */
        static Links joinTable(final EntityMetadata metadata, final RelationshipDescriptor relationship) {

            final String ownerName = metadata.entitySimpleName();
            final String targetName = relationship.targetSourceType().simpleName();
            final String table;

            if (relationship.mappedBy().isEmpty()) {

                table = NamingConventions.joinTableName(ownerName, targetName);
            } else {

                table = NamingConventions.joinTableName(targetName, ownerName);
            }
            return new Links(table, NamingConventions.joinColumnName(ownerName),
                NamingConventions.joinColumnName(targetName), metadata.boxedIdType());
        }

        /**
         * The links of an inverse one-to-many: the child's foreign-key column, one child row per link.
         *
         * @param  metadata     the owner's metadata.
         * @param  relationship the one-to-many.
         * @return              the child table.
         */
        static Links childTable(final EntityMetadata metadata, final RelationshipDescriptor relationship) {

            return new Links(NamingConventions.toSnakeCase(relationship.targetSourceType().simpleName()),
                ForeignKeyColumns.of(relationship.mappedBy(), ""), "", metadata.boxedIdType());
        }
    }
}
