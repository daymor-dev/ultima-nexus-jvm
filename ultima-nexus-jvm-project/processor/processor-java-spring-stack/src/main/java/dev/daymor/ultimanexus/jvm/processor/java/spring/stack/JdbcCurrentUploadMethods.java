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
 * Emits the current-upload statements of a Spring Data JDBC file repository over {@code JdbcClient}.
 *
 * <p>
 * The SQL text is the one {@link CurrentUploadQueries} gives the JPA repository, so the claim, the lock, the move and
 * the release read the same on every store. The repository interface declares the methods; this class implements them.
 * </p>
 *
 * {@snippet :
 *
 * new JdbcCurrentUploadMethods("track_current", fileEntity, ownerIdType, "id, owner_id").appendTo(builder, true, true);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcFileRepositoryGenerator
 * @since  0.9.0
 */
final class JdbcCurrentUploadMethods {

    /** The injected client field. */
    private static final String CLIENT = "jdbc";

    /** The owner-id parameter name. */
    private static final String OWNER_ID = "ownerId";

    /** The source-id parameter name. */
    private static final String SOURCE_ID = "sourceId";

    /** The statement opening a named-parameter statement. */
    private static final String SQL = "return $N.sql($S)\n";

    /** The binding of the owner. */
    private static final String PARAM_OWNER = "    .param($S, $N)\n";

    /** The row mapper's method name. */
    private static final String ROW_METHOD = "row";

    /** The listing of rows through the row mapper. */
    private static final String LIST_ROWS = "    .query((rows, index) -> $N(rows)).list();\n";

    /** The current-upload table. */
    private final String currentTable;

    /** The generated file-metadata entity type. */
    private final ClassName fileEntityType;

    /** The owning entity's boxed id type. */
    private final TypeName ownerIdType;

    /** The file table's column list. */
    private final String columns;

    JdbcCurrentUploadMethods(
        final String current, final ClassName fileEntity, final TypeName ownerId, final String columnList) {

        this.currentTable = current;
        this.fileEntityType = fileEntity;
        this.ownerIdType = ownerId;
        this.columns = columnList;
    }

    /**
     * Adds the statements to the repository implementation.
     *
     * @param builder      the repository implementation being generated.
     * @param keepsCurrent whether the attachment's uploads move the current one.
     * @param readsCurrent whether the attachment's reads go through the current upload.
     * @param fileTable    the attachment's file table.
     */
    void appendTo(
        final TypeSpec.Builder builder, final boolean keepsCurrent, final boolean readsCurrent,
        final String fileTable) {

        final CurrentUploadQueries queries
            = new CurrentUploadQueries(ownerIdType, fileEntityType, fileTable, currentTable, true);

        builder.addMethod(findBySource(fileTable));

        if (readsCurrent) {

            builder.addMethod(
                base(CurrentUploadQueries.FIND_CURRENT, rows()).addCode(SQL, CLIENT, queries.currentRowsSql())
                    .addCode(PARAM_OWNER, OWNER_ID, OWNER_ID)
                    .addCode(LIST_ROWS, ROW_METHOD)
                    .build());
        }

        if (keepsCurrent) {

            final TypeName source = ParameterizedTypeName.get(ClassName.get(Optional.class), ClassName.get(UUID.class));
            builder.addMethod(write(CurrentUploadQueries.CLAIM, queries.claimSql()))
                .addMethod(scalar(CurrentUploadQueries.LOCK, source, queries.lockSql()))
                .addMethod(scalar(CurrentUploadQueries.CURRENT_SOURCE, source, queries.currentSourceSql()))
                .addMethod(write(CurrentUploadQueries.MOVE, queries.moveSql()))
                .addMethod(write(CurrentUploadQueries.RELEASE, queries.releaseSql()));
        }
    }

    private MethodSpec findBySource(final String fileTable) {

        return base(CurrentUploadQueries.FIND_BY_SOURCE, rows()).addParameter(sourceParameter())
            .addCode(SQL, CLIENT,
                "SELECT "
                    + columns
                    + " FROM "
                    + fileTable
                    + " WHERE owner_id = :ownerId AND source_id = :sourceId ORDER BY filename")
            .addCode(PARAM_OWNER, OWNER_ID, OWNER_ID)
            .addCode(PARAM_OWNER, SOURCE_ID, SOURCE_ID)
            .addCode(LIST_ROWS, ROW_METHOD)
            .build();
    }

    private MethodSpec scalar(final String name, final TypeName returns, final String sql) {

        return base(name, returns).addCode(SQL, CLIENT, sql)
            .addCode(PARAM_OWNER, OWNER_ID, OWNER_ID)
            .addCode("    .query($T.class).optional();\n", UUID.class)
            .build();
    }

    private MethodSpec write(final String name, final String sql) {

        return base(name, TypeName.INT).addParameter(sourceParameter())
            .addCode(SQL, CLIENT, sql)
            .addCode(PARAM_OWNER, OWNER_ID, OWNER_ID)
            .addCode("    .param($S, sourceId).update();\n", SOURCE_ID)
            .build();
    }

    private MethodSpec.Builder base(final String name, final TypeName returns) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returns)
            .addParameter(ParameterSpec.builder(ownerIdType, OWNER_ID).addModifiers(Modifier.FINAL).build());
    }

    private static ParameterSpec sourceParameter() {

        return ParameterSpec.builder(ClassName.get(UUID.class), SOURCE_ID).addModifiers(Modifier.FINAL).build();
    }

    private TypeName rows() {

        return ParameterizedTypeName.get(ClassName.get(List.class), fileEntityType);
    }
}
