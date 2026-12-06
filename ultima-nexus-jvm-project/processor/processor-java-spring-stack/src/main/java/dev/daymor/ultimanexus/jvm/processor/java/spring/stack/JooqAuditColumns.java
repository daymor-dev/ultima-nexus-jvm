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

import java.time.ZoneOffset;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalAuditFields;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the audit columns of the writes of a generated jOOQ adapter of an auditable entity.
 *
 * <p>
 * jOOQ writes the columns a statement names and no others, so the adapter names the audit columns itself: a new row
 * sets all four from one {@link AuditStampEmitter mark}, a rewrite sets the two last-modification columns, and the
 * creation columns appear in no {@code UPDATE}, which is what keeps them as they were. The instant is written as the
 * {@code OffsetDateTime} jOOQ maps a {@code timestamptz} to, and the write reports the instant it stamped, so the
 * {@code Last-Modified} it answers needs no extra query. Every method is inert for an entity that is not auditable.
 * </p>
 *
 * {@snippet :
 *
 * JooqAuditColumns.appendCreatedSets(code, metadata, tablesType, "SIGNAL");
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqSnapshotMethods
 * @since  0.9.0
 */
final class JooqAuditColumns {

    /** The assignment of one column of an insert or update. */
    private static final String SET_COLUMN = "    .set($T.$L.$L, $L)\n";

    /** The head of a statement putting one column into the map of a write by field name. */
    private static final String PUT_COLUMN = "$N.put($T.$L.$L, ";

    /** The mark's instant, as the offset date-time a {@code timestamptz} column holds. */
    private static final String AT = "mark.at().atOffset($T.UTC)";

    /** The mark's author. */
    private static final String BY = "mark.by()";

    private JooqAuditColumns() {

        // Not instantiable
    }

    /**
     * Adds the audit-stamp field.
     *
     * @param adapter  the adapter under construction.
     * @param metadata the entity metadata.
     */
    static void addField(final TypeSpec.Builder adapter, final EntityMetadata metadata) {

        new AuditStampEmitter(metadata).addField(adapter);
    }

    /**
     * Injects the application's auditor and builds the audit stamp over it.
     *
     * @param constructor the adapter's constructor under construction.
     * @param metadata    the entity metadata.
     */
    static void inject(final MethodSpec.Builder constructor, final EntityMetadata metadata) {

        new AuditStampEmitter(metadata).inject(constructor);
    }

    /**
     * The statement taking the mark of one write, empty for an entity that is not auditable.
     *
     * @param  metadata the entity metadata.
     * @return          the statement.
     */
    static CodeBlock mark(final EntityMetadata metadata) {

        return new AuditStampEmitter(metadata).mark();
    }

    /**
     * Appends the four assignments of a new row.
     *
     * @param code     the statement under construction.
     * @param metadata the entity metadata.
     * @param tables   the code generator's {@code Tables} class.
     * @param table    the table constant of the entity.
     */
    static void appendCreatedSets(
        final CodeBlock.Builder code, final EntityMetadata metadata, final ClassName tables, final String table) {

        if (!metadata.auditable()) {

            return;
        }
        code.add(set(tables, table, RelationalAuditFields.CREATED_AT, true));
        code.add(set(tables, table, RelationalAuditFields.CREATED_BY, false));
        appendModifiedSets(code, metadata, tables, table);
    }

    /**
     * Appends the two assignments of a row that is rewritten.
     *
     * @param code     the statement under construction.
     * @param metadata the entity metadata.
     * @param tables   the code generator's {@code Tables} class.
     * @param table    the table constant of the entity.
     */
    static void appendModifiedSets(
        final CodeBlock.Builder code, final EntityMetadata metadata, final ClassName tables, final String table) {

        if (!metadata.auditable()) {

            return;
        }
        code.add(set(tables, table, RelationalAuditFields.LAST_MODIFIED_AT, true));
        code.add(set(tables, table, RelationalAuditFields.LAST_MODIFIED_BY, false));
    }

    /**
     * Appends the last-modification columns to the map of columns a write by field name sets.
     *
     * @param code     the method body under construction.
     * @param metadata the entity metadata.
     * @param tables   the code generator's {@code Tables} class.
     * @param table    the table constant of the entity.
     * @param changes  the name of the map collecting the columns.
     */
    static void appendModifiedChanges(
        final CodeBlock.Builder code, final EntityMetadata metadata, final ClassName tables, final String table,
        final String changes) {

        if (!metadata.auditable()) {

            return;
        }
        code.addStatement(PUT_COLUMN + AT + ")", changes, tables, table, column(RelationalAuditFields.LAST_MODIFIED_AT),
            ZoneOffset.class);
        code.addStatement(PUT_COLUMN + BY + ")", changes, tables, table,
            column(RelationalAuditFields.LAST_MODIFIED_BY));
    }

    /**
     * Appends the statement returning what a write answered: the model alone, or paired with the snapshot of the
     * instant the write stamped, which is what {@code Last-Modified} reports.
     *
     * @param code      the method body under construction.
     * @param versioned whether the write reports the snapshot.
     * @param model     the format of the expression yielding the model.
     * @param arguments the arguments of that format.
     */
    static void appendReturn(
        final CodeBlock.Builder code, final boolean versioned, final String model, final Object... arguments) {

        if (!versioned) {

            code.addStatement("return " + model, arguments);
            return;
        }
        final Object[] all = new Object[arguments.length + 2];
        all[0] = SpringClassNames.VERSIONED_RESULT;
        System.arraycopy(arguments, 0, all, 1, arguments.length);
        all[all.length - 1] = SpringClassNames.VERSION_SNAPSHOT;
        code.addStatement("return new $T<>(" + model + ", new $T(null, mark.at()))", all);
    }

    private static
        CodeBlock set(final ClassName tables, final String table, final String property, final boolean instant) {

        if (instant) {

            return CodeBlock.of(SET_COLUMN, tables, table, column(property), CodeBlock.of(AT, ZoneOffset.class));
        }
        return CodeBlock.of(SET_COLUMN, tables, table, column(property), BY);
    }

    private static String column(final String property) {

        return JooqColumns.member(NamingConventions.toSnakeCase(property));
    }
}
