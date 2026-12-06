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
import java.util.Optional;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.java.spring.file.CurrentUploadQueries;

/**
 * Implements, with jOOQ, the current-upload methods the attachment's repository interface declares.
 *
 * <p>
 * The same statements the JPA repository carries as native queries — claim with {@code ON CONFLICT DO
 * NOTHING}, lock with {@code FOR UPDATE}, move, release, and the join the reads go through — written against
 * the code generator's tables, and the unlocked read of the current upload a background derivation checks.
 * {@code promote}, the transaction tying them together, stays the interface's
 * default method.
 * </p>
 *
 * {@snippet :
 *
 * new JooqCurrentUploadMethods(tables, "RECORDING_ARTWORK_FILE", "RECORDING_ARTWORK_CURRENT", fileEntity, uuid)
 *     .appendTo(builder, true, true);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JooqCurrentUploadMethods {

    /** The injected jOOQ {@code DSLContext} field. */
    private static final String DSL = "dsl";

    /** The owner parameter. */
    private static final String OWNER_ID = "ownerId";

    /** The upload parameter. */
    private static final String SOURCE_ID = "sourceId";

    /** Reads the upload the owner's row of the current-upload table names. */
    private static final String SELECT_SOURCE = "return $N.select($T.$L.SOURCE_ID).from($T.$L).where(";

    /** Selects the owner's row of a table. */
    private static final String OWNER_IS = "$T.$L.OWNER_ID.eq(ownerId)";

    /** The code generator's {@code Tables} class. */
    private final ClassName tables;

    /** The attachment's file table constant. */
    private final String fileTable;

    /** The governing current-upload table constant. */
    private final String currentTable;

    /** The attachment's metadata entity. */
    private final ClassName fileEntityType;

    /** The owning entity's id type. */
    private final TypeName ownerIdType;

    JooqCurrentUploadMethods(
        final ClassName tablesType, final String files, final String current, final ClassName fileEntity,
        final TypeName ownerId) {

        this.tables = tablesType;
        this.fileTable = files;
        this.currentTable = current;
        this.fileEntityType = fileEntity;
        this.ownerIdType = ownerId;
    }

    /**
     * Adds the implementations the attachment's repository interface declares.
     *
     * @param builder      the jOOQ repository being generated.
     * @param keepsCurrent whether the attachment's uploads move the current one.
     * @param readsCurrent whether the attachment's reads go through the current upload.
     */
    void appendTo(final TypeSpec.Builder builder, final boolean keepsCurrent, final boolean readsCurrent) {

        builder.addMethod(findBySource());

        if (readsCurrent) {

            builder.addMethod(findCurrent());
        }

        if (keepsCurrent) {

            builder
                .addMethod(write(CurrentUploadQueries.CLAIM,
                    "return $N.insertInto($T.$L).set($T.$L.OWNER_ID, ownerId).set($T.$L.SOURCE_ID, sourceId)"
                        + ".onConflictDoNothing().execute()",
                    DSL, tables, currentTable, tables, currentTable, tables, currentTable))
                .addMethod(lock())
                .addMethod(currentSource())
                .addMethod(write(CurrentUploadQueries.MOVE,
                    "return $N.update($T.$L).set($T.$L.SOURCE_ID, sourceId).where(" + OWNER_IS + ").execute()", DSL,
                    tables, currentTable, tables, currentTable, tables, currentTable))
                .addMethod(write(CurrentUploadQueries.RELEASE,
                    "return $N.deleteFrom($T.$L).where(" + OWNER_IS + ".and($T.$L.SOURCE_ID.eq(sourceId))).execute()",
                    DSL, tables, currentTable, tables, currentTable, tables, currentTable));
        }
    }

    private MethodSpec findBySource() {

        return method(CurrentUploadQueries.FIND_BY_SOURCE, rows())
            .addParameter(parameter(TypeName.get(UUID.class), SOURCE_ID))
            .addStatement(
                "return $N.selectFrom($T.$L).where("
                    + OWNER_IS
                    + ".and($T.$L.SOURCE_ID.eq(sourceId))).orderBy($T.$L.FILENAME).fetchInto($T.class)",
                DSL, tables, fileTable, tables, fileTable, tables, fileTable, tables, fileTable, fileEntityType)
            .build();
    }

    private MethodSpec findCurrent() {

        return method(CurrentUploadQueries.FIND_CURRENT, rows())
            .addStatement(
                "return $N.select($T.$L.fields()).from($T.$L)"
                    + ".join($T.$L).on($T.$L.OWNER_ID.eq($T.$L.OWNER_ID).and($T.$L.SOURCE_ID.eq($T.$L.SOURCE_ID)))"
                    + ".where("
                    + OWNER_IS
                    + ").orderBy($T.$L.FILENAME).fetchInto($T.class)",
                DSL, tables, fileTable, tables, fileTable, tables, currentTable, tables, currentTable, tables,
                fileTable, tables, currentTable, tables, fileTable, tables, fileTable, tables, fileTable,
                fileEntityType)
            .build();
    }

    private MethodSpec lock() {

        return method(CurrentUploadQueries.LOCK,
            ParameterizedTypeName.get(ClassName.get(Optional.class), TypeName.get(UUID.class)))
            .addStatement(SELECT_SOURCE + OWNER_IS + ").forUpdate().fetchOptional($T.$L.SOURCE_ID)", DSL, tables,
                currentTable, tables, currentTable, tables, currentTable, tables, currentTable)
            .build();
    }

    // The same read as the lock without FOR UPDATE: a background derivation only asks whether its upload is still
    // current, and holding the owner's row while it derives would serialise every upload behind the job.
    private MethodSpec currentSource() {

        return method(CurrentUploadQueries.CURRENT_SOURCE,
            ParameterizedTypeName.get(ClassName.get(Optional.class), TypeName.get(UUID.class)))
            .addStatement(SELECT_SOURCE + OWNER_IS + ").fetchOptional($T.$L.SOURCE_ID)", DSL, tables, currentTable,
                tables, currentTable, tables, currentTable, tables, currentTable)
            .build();
    }

    private MethodSpec write(final String name, final String statement, final Object... arguments) {

        return method(name, TypeName.INT).addParameter(parameter(TypeName.get(UUID.class), SOURCE_ID))
            .addStatement(statement, arguments)
            .build();
    }

    private MethodSpec.Builder method(final String name, final TypeName returns) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returns)
            .addParameter(parameter(ownerIdType, OWNER_ID));
    }

    private TypeName rows() {

        return ParameterizedTypeName.get(ClassName.get(List.class), fileEntityType);
    }

    private static ParameterSpec parameter(final TypeName type, final String name) {

        return ParameterSpec.builder(type, name).addModifiers(Modifier.FINAL).build();
    }
}
