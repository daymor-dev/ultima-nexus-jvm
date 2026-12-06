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
import java.util.Locale;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Emits the read half of a jOOQ adapter's relationship handling.
 *
 * <p>
 * jOOQ maps a row's own columns and stops there, so an entity comes back
 * with its relationships unset — a foreign-key column lands nowhere,
 * because the entity holds the related object rather than its id. This
 * emits the method that puts them back: one query per relationship,
 * issued after the row is mapped and before the entity mapper runs.
 * </p>
 *
 * {@snippet :
 *
 * MethodSpec hydrate = new JooqHydrationEmitter(metadata).hydrateMethod(entityType, tablesClass);
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqRelationshipEmitter
 * @since  0.9.0
 */
final class JooqHydrationEmitter {

    /** The generated method loading an entity's owned relationships. */
    static final String HYDRATE_METHOD = "hydrateRelationships";

    /** {@code java.util.LinkedHashSet}, the collection a fetched association lands in. */
    private static final ClassName LINKED_HASH_SET = ClassName.get("java.util", "LinkedHashSet");

    /** The injected {@code DSLContext} field name. */
    private static final String DSL_FIELD = "dsl";

    /** The soft-delete flag column of a soft-deleting target's table. */
    private static final String DELETED_COLUMN = "DELETED";

    /** The id column every generated table carries. */
    private static final String ID_COLUMN = "id";

    /** The local holding the entity a relationship is read for. */
    private static final String ENTITY_LOCAL = "entity";

    /** The entity whose relationships are read. */
    private final EntityMetadata metadata;

    /** The tenant confinement of the entity's and its related tables. */
    private final JooqTenantScope tenancy;

    /**
     * Creates an emitter for one entity's relationship reads.
     *
     * @param entityMetadata the entity metadata.
     * @param tenantScope    the tenant confinement of the entity's and its related tables.
     */
    JooqHydrationEmitter(final EntityMetadata entityMetadata, final JooqTenantScope tenantScope) {

        this.metadata = entityMetadata;
        this.tenancy = tenantScope;
    }

    private List<JooqRelationship> toOneRelationships() {

        return JooqRelationship.ownedBy(metadata).stream().filter(JooqRelationship::isToOne).toList();
    }

    private List<JooqRelationship> joinTableRelationships() {

        return JooqRelationship.ownedBy(metadata).stream().filter(r -> !r.isToOne()).toList();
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
     * Returns the jOOQ column member for a snake-case column name.
     *
     * @param  column the column name.
     * @return        the uppercase column member name.
     */
    private static String columnMemberName(final String column) {

        return column.toUpperCase(Locale.ROOT);
    }

    /**
     * Builds the method that loads an entity's owned relationships, which
     * jOOQ's row mapper leaves unset.
     *
     * <p>
     * jOOQ maps a row's columns and nothing else — a foreign-key column
     * lands nowhere, because the entity holds the related object rather
     * than its id. Each owned relationship is therefore fetched here and
     * set on a rebuilt entity: a to-one by selecting the related row
     * through the foreign key, a many-to-many by selecting the related
     * rows through the join table. The entity mapper then carries them
     * on to the model.
     * </p>
     *
     * @param  entityType the generated entity type.
     * @param  tableType  the generated {@code Tables} class.
     * @return            the hydration method.
     */
    MethodSpec hydrateMethod(final ClassName entityType, final ClassName tableType) {

        final CodeBlock.Builder code = CodeBlock.builder();
        code.addStatement("final $T builder = $N.toBuilder()", entityType.nestedClass("Builder"), ENTITY_LOCAL);

        for (final JooqRelationship relationship: toOneRelationships()) {

            appendToOneFetch(code, relationship, tableType);
        }

        for (final JooqRelationship relationship: joinTableRelationships()) {

            appendJoinTableFetch(code, relationship, tableType);
        }
        return MethodSpec.methodBuilder(HYDRATE_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(entityType)
            .addParameter(ParameterSpec.builder(entityType, ENTITY_LOCAL).addModifiers(Modifier.FINAL).build())
            .addCode(code.build())
            .addStatement("return builder.build()")
            .build();
    }

    /**
     * Appends the fetch of one to-one relationship, reading the related
     * row through the foreign-key column held on this entity's row.
     *
     * @param code         the method body under construction.
     * @param relationship the relationship to fetch.
     * @param tableType    the generated {@code Tables} class.
     */
    private void appendToOneFetch(
        final CodeBlock.Builder code, final JooqRelationship relationship, final ClassName tableType) {

        final String local = relationship.property().fieldName() + "Id";
        code.addStatement(
            "final $T $N = $N.select($T.$L.$L).from($T.$L).where($T.$L.$L.eq($N.getId())$L)" + ".fetchOne($T.$L.$L)",
            metadata.boxedIdType(), local, DSL_FIELD, tableType, tableConstantName(), relationship.columnMember(),
            tableType, tableConstantName(), tableType, tableConstantName(), columnMemberName(ID_COLUMN), ENTITY_LOCAL,
            tenancy.and(), tableType, tableConstantName(), relationship.columnMember());
        code.beginControlFlow("if ($N != null)", local);
        code.addStatement("builder.$N($N.selectFrom($T.$L).where($T.$L.$L.eq($N)$L).fetchOneInto($T.class))",
            relationship.property().fieldName(), DSL_FIELD, tableType, targetTableMember(relationship), tableType,
            targetTableMember(relationship), columnMemberName(ID_COLUMN), local, targetVisible(relationship, tableType),
            relationship.targetEntityType());
        code.endControlFlow();
    }

    /**
     * Appends the fetch of one many-to-many relationship, reading the
     * related rows through the join table.
     *
     * @param code         the method body under construction.
     * @param relationship the relationship to fetch.
     * @param tableType    the generated {@code Tables} class.
     */
    private void appendJoinTableFetch(
        final CodeBlock.Builder code, final JooqRelationship relationship, final ClassName tableType) {

        code.addStatement(
            "builder.$N(new $T<>($N.select($T.$L.fields()).from($T.$L).join($T.$L)"
                + ".on($T.$L.$L.eq($T.$L.$L)).where($T.$L.$L.eq($N.getId())$L).fetchInto($T.class)))",
            relationship.property().fieldName(), LINKED_HASH_SET, DSL_FIELD, tableType, targetTableMember(relationship),
            tableType, targetTableMember(relationship), tableType, relationship.joinTableMember(), tableType,
            targetTableMember(relationship), columnMemberName(ID_COLUMN), tableType, relationship.joinTableMember(),
            relationship.targetColumnMember(), tableType, relationship.joinTableMember(),
            relationship.ownerColumnMember(), ENTITY_LOCAL, targetVisible(relationship, tableType),
            relationship.targetEntityType());
    }

    // A row pointing at a soft-deleted target keeps its key but gets no target: the target's own listing hides it, so
    // the reference reads as absent here too rather than exposing the data of a row that was deleted.
    // A target of another tenant reads as absent too: a reference stored before the target was confined, or written
    // around the adapter, never discloses another tenant's row.
    private CodeBlock targetVisible(final JooqRelationship relationship, final ClassName tableType) {

        final CodeBlock.Builder visible = CodeBlock.builder();

        if (relationship.property().relationship().targetSoftDelete()) {

            visible.add(".and($T.$L.$L.isFalse())", tableType, targetTableMember(relationship), DELETED_COLUMN);
        }
        return visible.add(tenancy.andRelated(targetTableMember(relationship),
            relationship.property().relationship().targetAccess().tenantScoped())).build();
    }

    /**
     * Returns the jOOQ {@code Tables} member of the table the related
     * entity's own rows live in.
     *
     * @param  relationship the relationship whose target is named.
     * @return              the uppercase table member name.
     */
    private static String targetTableMember(final JooqRelationship relationship) {

        return NamingConventions.toSnakeCase(relationship.property().relationship().targetSourceType().simpleName())
            .toUpperCase(Locale.ROOT);
    }
}
