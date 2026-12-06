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

import java.util.Locale;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;

/**
 * Emits the narrowing of a jOOQ adapter whose entity is owned through a
 * parent: the parent's own owner condition, applied to the parent's table in
 * the same statement, so the entity carries no owner column of its own.
 *
 * {@snippet :
 *
 * JooqParentOwnership parent = new JooqParentOwnership(metadata, tablesType, "ownership", "ID", "NOTE");
 *
 * CodeBlock condition = parent.ownedBy("owner");
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqOwnershipEmitter
 * @since  0.9.0
 */
final class JooqParentOwnership {

    /** The entity whose rows are narrowed. */
    private final EntityMetadata metadata;

    /** The generated {@code Tables} class. */
    private final ClassName tablesType;

    /** The entity's table constant on {@link #tablesType}. */
    private final String tableConstant;

    /** The adapter's ownership bean field. */
    private final String ownershipField;

    /** The id column member every generated table carries. */
    private final String idMember;

    /**
     * Creates the emission for one entity owned through a parent.
     *
     * @param entityMetadata the entity metadata.
     * @param tables         the generated {@code Tables} class.
     * @param table          the entity's table constant on it.
     * @param ownership      the adapter's ownership bean field.
     * @param id             the id column member every generated table carries.
     */
    JooqParentOwnership(
        final EntityMetadata entityMetadata, final ClassName tables, final String table, final String ownership,
        final String id) {

        this.metadata = entityMetadata;
        this.tablesType = tables;
        this.tableConstant = table;
        this.ownershipField = ownership;
        this.idMember = id;
    }

    // An entity owned through a parent is narrowed by the parent's own owner condition, applied to the parent's
    // table in the same statement, so the entity carries no owner column of its own.
    CodeBlock reach(final CodeBlock scope) {

        final TargetAccess parent = parent();
        final String parentTable = parentTableConstant(parent);
        final String foreignKey = metadata.ownerParentColumn().toUpperCase(Locale.ROOT);

        // The parent's published flag and second subject are columns only when it declares them; its granted
        // rows are matched by its identifier, which this statement already names.
        return CodeBlock.of("$T.throughParent($T.$L.$L, $T.$L, $T.$L.$L, $T.$L.$L, $L, $L, $L)",
            JooqClassNames.JOOQ_OWNED_ROWS, tablesType, tableConstant, foreignKey, tablesType, parentTable, tablesType,
            parentTable, idMember, tablesType, parentTable, member(parent.ownerColumn()),
            optionalMember(parentTable, parent.publishedColumn()), optionalMember(parentTable, parent.partyColumn()),
            scope);
    }

    /**
     * The condition on the child's rows that selects the ones whose parent the owner owns.
     *
     * @param  ownerParam the name of the variable holding the owner.
     * @return            the condition expression.
     */
    CodeBlock ownedBy(final String ownerParam) {

        return reach(CodeBlock.of("$T.ownedOnly($N)", OwnedRowClassNames.OWNERSHIP_SCOPE, ownerParam));
    }

    /**
     * The method answering whether the parent an owned child names is writable.
     *
     * @param  dslField the adapter's context field.
     * @return          the method specification, for an entity owned through a parent.
     */
    MethodSpec parentWritable(final String dslField) {

        final TargetAccess parent = parent();
        final String parentTable = parentTableConstant(parent);
        final CodeBlock writableParents;

        if (parent.publishedColumn().isEmpty()) {

            writableParents = CodeBlock.of("$T.scoped($T.$L.$L, $N.writableScope())", JooqClassNames.JOOQ_OWNED_ROWS,
                tablesType, parentTable, member(parent.ownerColumn()), ownershipField);
        } else {

            writableParents = CodeBlock.of("$T.scoped($T.$L.$L, $T.$L.$L, $N.writableScope())",
                JooqClassNames.JOOQ_OWNED_ROWS, tablesType, parentTable, member(parent.ownerColumn()), tablesType,
                parentTable, member(parent.publishedColumn()), ownershipField);
        }

        return MethodSpec.methodBuilder("parentWritable")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addParameter(ParameterSpec.builder(Object.class, "parentId").addModifiers(Modifier.FINAL).build())
            .addStatement("return $T.parentReachable($N, $T.$L, $T.$L.$L, parentId, $L)",
                JooqClassNames.JOOQ_OWNED_ROWS, dslField, tablesType, parentTable, tablesType, parentTable, idMember,
                writableParents)
            .build();
    }

    private CodeBlock optionalMember(final String table, final String column) {

        if (column.isEmpty()) {

            return CodeBlock.of("null");
        }
        return CodeBlock.of("$T.$L.$L", tablesType, table, member(column));
    }

    private TargetAccess parent() {

        return metadata.ownerParentReference().orElseThrow().relationship().targetAccess();
    }

    private static String parentTableConstant(final TargetAccess parent) {

        return NamingConventions.toSnakeCase(parent.entityName()).toUpperCase(Locale.ROOT);
    }

    // The target access carries the column as the schema declares it, quoted when it is a reserved word.
    private static String member(final String column) {

        return column.replace("\"", "").toUpperCase(Locale.ROOT);
    }
}
