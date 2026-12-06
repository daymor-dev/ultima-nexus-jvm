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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.StoreClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantTestBinding;

/**
 * Writes rows straight into the entity's store from a generated HTTP-driven functional test, through the handle of
 * the store the entity is kept in, for a seed the application's own API cannot make (the entity serves no create).
 *
 * <p>
 * A JPA row is persisted through the {@code EntityManagerFactory}, a Spring Data JDBC row inserted through the
 * {@code JdbcAggregateTemplate}, a jOOQ row through the {@code DSLContext} and an R2DBC row through the
 * {@code R2dbcEntityTemplate}: the same beans {@link FtStoreCleanup} injects, so a suite of a JDBC, jOOQ or R2DBC
 * entity names no JPA type and starts in an application with no JPA at all. A row of a store that does not assign the
 * id itself is given the random id the generated adapter's create would have given it, a soft-deleting jOOQ row is
 * written live, and a row of a tenant-scoped entity is written for the tenant the suite runs as.
 * </p>
 *
 * {@snippet :
 * FtStoreSeeding.Store store = FtStoreSeeding.of(metadata, tablesPackage);
 * FtStoreSeeding.storeAll(method, store, List.of(FtStoreSeeding.Row.of(metadata, CodeBlock.of("aWidget()"))));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FtStoreSeeding {

    /** The name of the {@code Tables} class the jOOQ code generator writes. */
    private static final String TABLES = "Tables";

    /** A local variable holding a row expression. */
    private static final String DECLARE_ROW = "final var $N = $L";

    /** Opens the entity-manager block a JPA row is persisted in. */
    private static final String EM_OPEN = "try (var em = emf.createEntityManager())";

    /** Begins the JPA transaction. */
    private static final String EM_TX_BEGIN = "em.getTransaction().begin()";

    /** Commits the JPA transaction. */
    private static final String EM_TX_COMMIT = "em.getTransaction().commit()";

    /** The column constant of every table's tenant column. */
    private static final String TENANT_COLUMN = TenantTestBinding.TENANT_COLUMN.toUpperCase(Locale.ROOT);

    private FtStoreSeeding() {

        // Not instantiable
    }

    /**
     * Returns the store the entity's rows are written into.
     *
     * @param  metadata      the entity metadata.
     * @param  tablesPackage the package of the jOOQ code generator's {@code Tables} class.
     * @return               the store.
     */
    public static Store of(final EntityMetadata metadata, final String tablesPackage) {

        final AdapterPlan plan = metadata.adapterPlan();
        final Kind kind;

        if (plan.hasJooqOutput()) {

            kind = Kind.JOOQ;
        } else if (plan.hasR2dbcOutput()) {

            kind = Kind.R2DBC;
        } else if (plan.hasJdbcOutput()) {

            kind = Kind.JDBC;
        } else {

            kind = Kind.JPA;
        }
        return new Store(kind, tablesPackage, TenantTestBinding.applies(metadata));
    }

    /**
     * Adds the statements writing every row, in order.
     *
     * @param method the method under construction.
     * @param store  the store the rows are written into.
     * @param rows   the rows.
     */
    public static void storeAll(final MethodSpec.Builder method, final Store store, final List<Row> rows) {

        if (store.kind() == Kind.JPA) {

            method.beginControlFlow(EM_OPEN).addStatement(EM_TX_BEGIN);

            for (final Row row: rows) {

                method.addStatement("em.persist($L)", row.expression());
            }
            method.addStatement(EM_TX_COMMIT).endControlFlow();
            return;
        }

        for (final Row row: rows) {

            method.addStatement(insert(store, row, withId(row)));
        }
    }

    /**
     * Adds the statements writing one row and declaring a local variable holding the written row, its id assigned.
     *
     * @param method   the method under construction.
     * @param store    the store the row is written into.
     * @param variable the name of the local variable.
     * @param row      the row.
     */
    public static
        void storeAs(final MethodSpec.Builder method, final Store store, final String variable, final Row row) {

        switch (store.kind()) {

            case JPA -> method.addStatement(DECLARE_ROW, variable, row.expression())
                .beginControlFlow(EM_OPEN)
                .addStatement(EM_TX_BEGIN)
                .addStatement("em.persist($N)", variable)
                .addStatement(EM_TX_COMMIT)
                .endControlFlow();
            case JOOQ -> method.addStatement(DECLARE_ROW, variable, withId(row))
                .addStatement(insert(store, row, CodeBlock.of("$N", variable)));
            default -> method.addStatement(DECLARE_ROW, variable, insert(store, row, withId(row)));
        }
    }

    private static CodeBlock withId(final Row row) {

        if (!row.assignsId()) {

            return row.expression();
        }
        return CodeBlock.of("$L.toBuilder().id($T.randomUUID()).build()", row.expression(), SpringTestClassNames.UUID);
    }

    private static CodeBlock insert(final Store store, final Row row, final CodeBlock written) {

        return switch (store.kind()) {

            case JDBC -> CodeBlock.of("$L.insert($L)", jdbcOperations(store), written);
            case JOOQ -> jooqInsert(store, row, written);
            case R2DBC -> CodeBlock.of("$T.requireNonNull($L.insert($L).block())", SpringTestClassNames.OBJECTS,
                r2dbcOperations(store), written);
            case JPA -> throw new IllegalStateException("A JPA row is persisted inside a transaction");
        };
    }

    // The template confines a tenant-scoped row by stamping the bound tenant into it on insert; a row of an entity
    // that is not tenant-scoped passes through unchanged.
    private static CodeBlock jdbcOperations(final Store store) {

        if (!store.tenantBound()) {

            return CodeBlock.of("jdbcTemplate");
        }
        return CodeBlock.of("$T.of($N).confine(jdbcTemplate)", StoreClassNames.JDBC_TENANCY,
            TenantTestBinding.TENANT_CONTEXT_FIELD);
    }

    // The confined template stamps the bound tenant into a tenant-scoped row on insert, reading it from the thread the
    // suite seeds on; a row of an entity that is not tenant-scoped passes through unchanged.
    private static CodeBlock r2dbcOperations(final Store store) {

        if (!store.tenantBound()) {

            return CodeBlock.of("r2dbcTemplate");
        }
        return CodeBlock.of("$T.rowLevel($N).confine(r2dbcTemplate)", StoreClassNames.R2DBC_TENANCY,
            TenantTestBinding.TENANT_CONTEXT_FIELD);
    }

    // The soft-delete flag and the tenant live on the table only, so the row's own columns do not carry them.
    private static CodeBlock jooqInsert(final Store store, final Row row, final CodeBlock written) {

        final ClassName tables = ClassName.get(store.tablesPackage(), TABLES);
        final String table = NamingConventions.toSnakeCase(row.simpleName()).toUpperCase(Locale.ROOT);
        final CodeBlock.Builder insert = CodeBlock.builder()
            .add("$N.insertInto($T.$L).set($N.newRecord($T.$L, $L))", JooqTestFields.DSL_FIELD, tables, table,
                JooqTestFields.DSL_FIELD, tables, table, written);

        if (row.softDeleting()) {

            insert.add(".set($T.$L.DELETED, false)", tables, table);
        }

        if (row.tenantScoped() && store.tenantBound()) {

            insert.add(".set($T.$L.$L, $N())", tables, table, TENANT_COLUMN, TenantTestBinding.TEST_TENANT_METHOD);
        }

        // A jOOQ record maps the entity's scalar columns only, so a to-one reference is written as its key.
        for (final ForeignKey key: row.foreignKeys()) {

            insert.add(".set($T.$L.$L, $L)", tables, table, key.column(), key.value());
        }
        return insert.add(".execute()").build();
    }

    /**
     * The store a suite writes rows into, and how it reaches it.
     *
     * @param kind          the store the entity is kept in.
     * @param tablesPackage the package of the jOOQ code generator's {@code Tables} class.
     * @param tenantBound   whether the suite runs as a tenant, so its {@code TenantContext} confines the rows.
     */
    public record Store(Kind kind, String tablesPackage, boolean tenantBound) {}

    /** The stores a suite writes rows into directly. */
    public enum Kind {

        /** Persisted through a JPA entity manager. */
        JPA,

        /** Inserted through the Spring Data JDBC aggregate template. */
        JDBC,

        /** Inserted through the jOOQ DSL. */
        JOOQ,

        /** Inserted through the Spring Data R2DBC entity template. */
        R2DBC
    }

    /**
     * One row to write.
     *
     * @param expression   the expression building the row, an instance of the stored entity type.
     * @param simpleName   the simple name of the entity the row belongs to, naming its jOOQ table.
     * @param softDeleting whether the row's table carries a soft-delete flag the row must be created live in.
     * @param tenantScoped whether the row's table carries the tenant column.
     * @param assignsId    whether the row is given a random id before it is written.
     * @param foreignKeys  the references the row's own columns cannot carry, written as keys by a jOOQ insert.
     */
    public record Row(
        CodeBlock expression, String simpleName, boolean softDeleting, boolean tenantScoped, boolean assignsId,
        List<ForeignKey> foreignKeys) {

        /**
         * Creates a row naming no foreign key beside its own columns.
         *
         * @param expression   the expression building the row.
         * @param simpleName   the simple name of the entity the row belongs to.
         * @param softDeleting whether the row's table carries a soft-delete flag.
         * @param tenantScoped whether the row's table carries the tenant column.
         * @param assignsId    whether the row is given a random id before it is written.
         */
        public Row(
            final CodeBlock expression, final String simpleName, final boolean softDeleting, final boolean tenantScoped,
            final boolean assignsId) {

            this(expression, simpleName, softDeleting, tenantScoped, assignsId, List.of());
        }

        /**
         * Creates a row.
         *
         * @param expression   the expression building the row.
         * @param simpleName   the simple name of the entity the row belongs to.
         * @param softDeleting whether the row's table carries a soft-delete flag.
         * @param tenantScoped whether the row's table carries the tenant column.
         * @param assignsId    whether the row is given a random id before it is written.
         * @param foreignKeys  the references written as keys by a jOOQ insert.
         */
        public Row {

            foreignKeys = List.copyOf(foreignKeys);
        }

        /**
         * Returns a row of the entity under test.
         *
         * @param  metadata   the entity metadata.
         * @param  expression the expression building the row.
         * @return            the row.
         */
        public static Row of(final EntityMetadata metadata, final CodeBlock expression) {

            return new Row(expression, metadata.entitySimpleName(), metadata.softDelete(), metadata.tenantScoped(),
                SpringTestClassNames.UUID.equals(metadata.idType()));
        }

        /**
         * Returns a row of the entity a relationship of the entity under test points at.
         *
         * @param  relationship the relationship.
         * @param  expression   the expression building the row.
         * @return              the row.
         */
        public static Row target(final RelationshipDescriptor relationship, final CodeBlock expression) {

            return new Row(expression, relationship.targetSourceType().simpleName(), relationship.targetSoftDelete(),
                relationship.targetAccess().tenantScoped(), true);
        }

        /**
         * Returns the row with one more reference written as a key by a jOOQ insert.
         *
         * @param  key the reference.
         * @return     the row.
         */
        public Row withForeignKey(final ForeignKey key) {

            final List<ForeignKey> keys = new ArrayList<>(foreignKeys);
            keys.add(key);
            return new Row(expression, simpleName, softDeleting, tenantScoped, assignsId, keys);
        }
    }

    /**
     * A reference a jOOQ row holds as a column value.
     *
     * @param column the upper-case name of the column constant on the generated table.
     * @param value  the expression of the column's value.
     */
    public record ForeignKey(String column, CodeBlock value) {}
}
