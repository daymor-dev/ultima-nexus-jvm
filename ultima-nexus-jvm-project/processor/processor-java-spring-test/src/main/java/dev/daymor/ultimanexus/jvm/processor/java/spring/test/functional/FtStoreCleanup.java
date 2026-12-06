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
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.StoreClassNames;

/**
 * Decides how a generated HTTP-driven functional test empties the entity's store between tests, for every
 * backend the entity can be persisted through.
 *
 * <p>
 * A jOOQ entity is emptied through the {@code DSLContext}, a Spring Data JDBC entity through the
 * {@code JdbcAggregateTemplate}, an R2DBC entity through the {@code R2dbcEntityTemplate}, and a JPA entity
 * through the {@code EntityManagerFactory} the test base truncates every mapped table with. An entity with no
 * relational store has nothing to empty. Only the bean the chosen cleanup needs is injected: an application
 * persisting through JDBC or jOOQ alone has no JPA bean at all, and truncating the JPA-mapped tables would
 * leave this entity's rows behind.
 * </p>
 *
 * {@snippet :
 * FtStoreCleanup.addStoreField(typeBuilder, metadata);
 * typeBuilder.addMethod(FtStoreCleanup.storeAccessMethod(metadata, tablesPackage));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FtStoreCleanup {

    /** The name of the cleanup method the test base declares. */
    private static final String CLEAN_DATABASE = "cleanDatabase";

    /** The injected entity-manager factory a JPA entity is emptied through. */
    private static final String EMF_FIELD = "emf";

    private FtStoreCleanup() {

        // Not instantiable
    }

    /**
     * Adds the injected bean the entity's store is emptied through, or nothing for an entity with no
     * relational store. Used by a suite that needs that bean for nothing else; a suite seeding through the
     * same beans adds them itself and calls only {@link #storeAccessMethod(EntityMetadata, String)}.
     *
     * @param typeBuilder the test class under construction.
     * @param metadata    the entity metadata.
     */
    public static void addStoreField(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();

        if (plan.hasJooqOutput()) {

            typeBuilder.addField(autowiredField(StoreClassNames.DSL_CONTEXT, JooqTestFields.DSL_FIELD));
        } else if (plan.hasR2dbcOutput()) {

            typeBuilder.addField(autowiredField(StoreClassNames.R2DBC_ENTITY_TEMPLATE, "r2dbcTemplate"));
        } else if (plan.hasJdbcOutput()) {

            typeBuilder.addField(autowiredField(StoreClassNames.JDBC_AGGREGATE_TEMPLATE, "jdbcTemplate"));
        } else if (cleansThroughEntityManagerFactory(metadata)) {

            typeBuilder.addField(autowiredField(SpringTestClassNames.ENTITY_MANAGER_FACTORY, EMF_FIELD));
        }
    }

    /**
     * Returns whether the entity's store is emptied through the JPA entity-manager factory: a relational
     * store that is neither jOOQ, Spring Data JDBC nor R2DBC.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the suite needs the {@code EntityManagerFactory}.
     */
    public static boolean cleansThroughEntityManagerFactory(final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();
        return plan.hasRelationalStore() && !plan.hasJooqOutput() && !plan.hasR2dbcOutput() && !plan.hasJdbcOutput();
    }

    /**
     * Returns the method through which the test base empties the store before each test: a
     * {@code cleanDatabase()} override deleting the entity's rows through its store bean, the
     * {@code getEntityManagerFactory()} the base truncates through, or a {@code cleanDatabase()} doing nothing
     * for an entity with no relational store.
     *
     * @param  metadata      the entity metadata.
     * @param  tablesPackage the package holding the jOOQ code generator's {@code Tables} class.
     * @return               the store-access method.
     */
    public static MethodSpec storeAccessMethod(final EntityMetadata metadata, final String tablesPackage) {

        return access(metadata, tablesPackage, Set.of());
    }

    /**
     * Returns the store-access method, also emptying the tables of the rows the entity relates to when a suite
     * seeds them.
     *
     * <p>
     * The relationship suites write a graph of related rows behind the application. A JPA suite's base truncates
     * every mapped table; the other relational stores empty the entity's own table only, so the related tables are
     * emptied here too — the children of an inverse collection before the entity's rows, the targets of a
     * reference or a many-to-many after them, in the order the foreign keys allow.
     * </p>
     *
     * {@snippet :
     * typeBuilder.addMethod(FtStoreCleanup.relatedStoreAccessMethod(metadata, tablesPackage));
     * }
     *
     * @param  metadata      the entity metadata.
     * @param  tablesPackage the package holding the jOOQ code generator's {@code Tables} class.
     * @return               the store-access method.
     */
    public static MethodSpec relatedStoreAccessMethod(final EntityMetadata metadata, final String tablesPackage) {

        return access(metadata, tablesPackage, EnumSet.allOf(Related.class));
    }

    private static
        MethodSpec access(final EntityMetadata metadata, final String tablesPackage, final Set<Related> related) {

        final CodeBlock truncate
            = JooqTestFields.directTruncate(metadata, metadata.adapterPlan().hasJooqOutput(), tablesPackage);

        if (truncate != null) {

            final MethodSpec.Builder method = cleanDatabase();

            relatedDeletes(metadata, tablesPackage, related, Related.CHILDREN).forEach(method::addStatement);
            method.addStatement(truncate);
            relatedDeletes(metadata, tablesPackage, related, Related.TARGETS).forEach(method::addStatement);
            return method.build();
        }

        if (!metadata.adapterPlan().hasRelationalStore()) {

            return cleanDatabase()
                .addComment("The entity is not persisted to a database, so there is nothing to clean.")
                .build();
        }
        return MethodSpec.methodBuilder("getEntityManagerFactory")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.ENTITY_MANAGER_FACTORY)
            .addStatement("return $N", EMF_FIELD)
            .build();
    }

    /** The related rows a suite seeds, by the side of the entity's rows they are emptied on. */
    private enum Related {

        /** Children of an inverse collection, emptied before the entity's rows. */
        CHILDREN,

        /** Targets of a reference or a many-to-many, emptied after the entity's rows. */
        TARGETS
    }

    private static List<CodeBlock> relatedDeletes(
        final EntityMetadata metadata, final String tablesPackage, final Set<Related> wanted, final Related side) {

        final List<CodeBlock> deletes = new ArrayList<>();

        if (!wanted.contains(side)) {

            return deletes;
        }

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!property.isRelationship()
                || isChildCollection(property.relationship()) != (side == Related.CHILDREN)) {

                continue;
            }
            final RelationshipDescriptor relationship = property.relationship();
            final CodeBlock delete = deleteAll(metadata, tablesPackage, relationship);

            if (!deletes.contains(delete)) {

                deletes.add(delete);
            }
        }
        return deletes;
    }

    private static boolean isChildCollection(final RelationshipDescriptor relationship) {

        return relationship.type() == RelationshipDescriptor.Type.ONE_TO_MANY && !relationship.mappedBy().isEmpty();
    }

    private static CodeBlock deleteAll(
        final EntityMetadata metadata, final String tablesPackage, final RelationshipDescriptor target) {

        if (metadata.adapterPlan().hasJooqOutput()) {

            return CodeBlock.of("dsl.deleteFrom($T.$L).execute()", ClassName.get(tablesPackage, "Tables"),
                NamingConventions.toSnakeCase(target.targetSourceType().simpleName()).toUpperCase(Locale.ROOT));
        }

        if (metadata.adapterPlan().hasR2dbcOutput()) {

            return CodeBlock.of("r2dbcTemplate.delete($T.class).all().block()", target.targetEntityType());
        }
        return CodeBlock.of("jdbcTemplate.deleteAll($T.class)", target.targetEntityType());
    }

    private static MethodSpec.Builder cleanDatabase() {

        return MethodSpec.methodBuilder(CLEAN_DATABASE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class);
    }

    private static FieldSpec autowiredField(final TypeName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE).addAnnotation(SpringTestClassNames.AUTOWIRED).build();
    }
}
