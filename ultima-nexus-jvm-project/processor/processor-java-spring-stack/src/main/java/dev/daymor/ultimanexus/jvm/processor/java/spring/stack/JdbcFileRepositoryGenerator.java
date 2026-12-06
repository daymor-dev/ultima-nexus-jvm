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

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;

/**
 * Generates the Spring Data JDBC implementation of an entity's {@code {Entity}FileRepository}.
 *
 * <p>
 * {@code @StoreFile}'s metadata repository is declared as a plain interface on a store that is not JPA. The JPA
 * backend satisfies it with a JPA entity and a JPA repository, which an application with no JPA on its classpath
 * cannot compile; this generator emits an implementation over Spring's {@code JdbcClient}, which every Spring Data
 * JDBC application already has through its data source. The SQL of the current-upload statements is the same text
 * the JPA repository carries, so the two stores cannot drift.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile impl
 *     = new JdbcFileRepositoryGenerator(new JdbcFileRepositoryGenerator.Tables("track_file", "track_current"),
 *         repoType, entityType, TypeName.get(UUID.class), "proc.Name", shape).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStorageCoordinator
 * @since  0.9.0
 */
final class JdbcFileRepositoryGenerator {

    /** The simple-name suffix of the generated implementation. */
    private static final String IMPL_SUFFIX = "Impl";

    /** The injected client field. */
    private static final String CLIENT_FIELD = "jdbc";

    /** The {@code @Generated} annotation's value member. */
    private static final String VALUE_MEMBER = "value";

    /** The indent string for generated code. */
    private static final String INDENT = "    ";

    /** The owner-id parameter name shared by the owner-scoped reads. */
    private static final String OWNER_ID_PARAM = "ownerId";

    /** The row mapper's method name. */
    private static final String ROW_METHOD = "row";

    /** The result set's parameter name. */
    private static final String RESULT_SET = "rows";

    /** The column holding the identifier. */
    private static final String ID_COLUMN = "id";

    /** The column holding the name the file was uploaded under. */
    private static final String FILENAME_COLUMN = "filename";

    /** The column holding the size in bytes. */
    private static final String SIZE_COLUMN = "size";

    /** The column holding the checksum of a deduplicated file. */
    private static final String HASH_COLUMN = "content_hash";

    /** The file table's columns, in the order the entity's constructor takes them. */
    private static final String BASE_COLUMNS = "id, owner_id, source_id, storage_key, filename, content_type, size";

    /** The binding of a parameter to the argument of the same name. */
    private static final String PARAM = "    .param($S, $N)\n";

    /** The start of a named-parameter statement whose result is not returned. */
    private static final String SQL = "$N.sql($S)\n";

    /** The start of a named-parameter statement whose result is returned. */
    private static final String RETURN_SQL = "return $N.sql($S)\n";

    /** The names of the two tables the repository reads and writes. */
    private final Tables tables;

    /** The repository interface this implementation fulfils. */
    private final ClassName repositoryType;

    /** The generated file-metadata entity type. */
    private final ClassName fileEntityType;

    /** The owning entity's boxed id type. */
    private final TypeName ownerIdType;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** Whether, and how, the attachment follows each owner's current upload. */
    private final AttachmentShape shape;

    JdbcFileRepositoryGenerator(
        final Tables tableNames, final ClassName repository, final ClassName fileEntity, final TypeName ownerId,
        final String processor, final AttachmentShape attachment) {

        this.tables = tableNames;
        this.repositoryType = repository;
        this.fileEntityType = fileEntity;
        this.ownerIdType = ownerId;
        this.processorName = processor;
        this.shape = attachment;
    }

    /**
     * Generates the JDBC-backed repository implementation.
     *
     * @return the generated Java file.
     */
    JavaFile generate() {

        final ClassName client = JdbcStackClassNames.JDBC_CLIENT;
        final TypeSpec.Builder builder = TypeSpec.classBuilder(repositoryType.simpleName() + IMPL_SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(repositoryType)
            .addAnnotation(ClassName.get("org.springframework.stereotype", "Repository"))
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE_MEMBER, "$S", processorName)
                .build())
            .addField(FieldSpec.builder(client, CLIENT_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ParameterSpec.builder(client, CLIENT_FIELD).addModifiers(Modifier.FINAL).build())
                .addStatement("this.$N = $N", CLIENT_FIELD, CLIENT_FIELD)
                .build())
            .addMethod(rowMapper());

        addSave(builder);
        addFindByOwnerIdAndId(builder);
        addFindByOwnerId(builder);
        addDelete(builder);

        if (!shape.currentTable().isEmpty()) {

            new JdbcCurrentUploadMethods(tables.current(), fileEntityType, ownerIdType, columns()).appendTo(builder,
                shape.keepsCurrent(), shape.readsCurrent(), tables.file());
        }
        return JavaFile.builder(repositoryType.packageName(), builder.build())
            .indent(INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private MethodSpec rowMapper() {

        final String hash;

        if (shape.deduplicated()) {

            hash = ", " + RESULT_SET + ".getString(\"" + HASH_COLUMN + "\")";
        } else {

            hash = "";
        }
        return MethodSpec.methodBuilder(ROW_METHOD)
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(fileEntityType)
            .addParameter(
                ParameterSpec.builder(JdbcStackClassNames.RESULT_SET, RESULT_SET).addModifiers(Modifier.FINAL).build())
            .addException(JdbcStackClassNames.SQL_EXCEPTION)
            .addStatement(
                "return new $T($N.getObject($S, $T.class), $N.getObject($S, $T.class), $N.getObject($S, $T.class), "
                    + "$N.getString($S), $N.getString($S), $N.getString($S), $N.getLong($S)$L)",
                fileEntityType, RESULT_SET, ID_COLUMN, UUID.class, RESULT_SET, "owner_id", ownerIdType, RESULT_SET,
                "source_id", UUID.class, RESULT_SET, "storage_key", RESULT_SET, FILENAME_COLUMN, RESULT_SET,
                "content_type", RESULT_SET, SIZE_COLUMN, hash)
            .build();
    }

    private String columns() {

        if (shape.deduplicated()) {

            return BASE_COLUMNS + ", " + HASH_COLUMN;
        }
        return BASE_COLUMNS;
    }

    private void addSave(final TypeSpec.Builder builder) {

        final ClassName uuid = ClassName.get(UUID.class);
        final String values = ":id, :ownerId, :sourceId, :storageKey, :filename, :contentType, :size";
        final String insert
            = "INSERT INTO " + tables.file() + " (" + columns() + ") VALUES (" + values + hashValue() + ")";
        final MethodSpec.Builder save = MethodSpec.methodBuilder("save")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(fileEntityType)
            .addParameter(ParameterSpec.builder(fileEntityType, "entity").addModifiers(Modifier.FINAL).build())
            .addStatement("final $T newId = entity.getId() == null ? $T.randomUUID() : entity.getId()", uuid, uuid)
            .addCode(SQL, CLIENT_FIELD, insert)
            .addCode("    .param($S, newId)\n", ID_COLUMN)
            .addCode("    .param($S, entity.getOwnerId())\n", OWNER_ID_PARAM)
            .addCode("    .param($S, entity.getSourceId())\n", "sourceId")
            .addCode("    .param($S, entity.getStorageKey())\n", "storageKey")
            .addCode("    .param($S, entity.getFilename())\n", FILENAME_COLUMN)
            .addCode("    .param($S, entity.getContentType())\n", "contentType")
            .addCode("    .param($S, entity.getSize())\n", SIZE_COLUMN);

        if (shape.deduplicated()) {

            save.addCode("    .param($S, entity.getContentHash())\n", "contentHash");
        }
        builder.addMethod(save.addCode("    .update();\n")
            .addStatement(
                "return new $T(newId, entity.getOwnerId(), entity.getSourceId(), entity.getStorageKey(), "
                    + "entity.getFilename(), entity.getContentType(), entity.getSize()$L)",
                fileEntityType, savedContentHash())
            .build());
    }

    private String select(final String clause) {

        return "SELECT " + columns() + " FROM " + tables.file() + clause;
    }

    private String hashValue() {

        if (shape.deduplicated()) {

            return ", :contentHash";
        }
        return "";
    }

    private String savedContentHash() {

        if (shape.deduplicated()) {

            return ", entity.getContentHash()";
        }
        return "";
    }

    private void addFindByOwnerIdAndId(final TypeSpec.Builder builder) {

        builder.addMethod(MethodSpec.methodBuilder("findByOwnerIdAndId")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Optional.class), fileEntityType))
            .addParameter(ParameterSpec.builder(ownerIdType, OWNER_ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(ClassName.get(UUID.class), ID_COLUMN).addModifiers(Modifier.FINAL).build())
            .addCode(RETURN_SQL, CLIENT_FIELD, select(" WHERE owner_id = :ownerId AND id = :id"))
            .addCode(PARAM, OWNER_ID_PARAM, OWNER_ID_PARAM)
            .addCode(PARAM, ID_COLUMN, ID_COLUMN)
            .addCode("    .query((rows, index) -> $N(rows)).optional();\n", ROW_METHOD)
            .build());
    }

    // Ordered by filename because the row carries no upload time, and an unordered select may answer in any order,
    // which would reshuffle an attachment list on every refresh.
    private void addFindByOwnerId(final TypeSpec.Builder builder) {

        builder.addMethod(MethodSpec.methodBuilder("findByOwnerIdOrderByFilenameAsc")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), fileEntityType))
            .addParameter(ParameterSpec.builder(ownerIdType, OWNER_ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(RETURN_SQL, CLIENT_FIELD, select(" WHERE owner_id = :ownerId ORDER BY filename"))
            .addCode(PARAM, OWNER_ID_PARAM, OWNER_ID_PARAM)
            .addCode("    .query((rows, index) -> $N(rows)).list();\n", ROW_METHOD)
            .build());
    }

    private void addDelete(final TypeSpec.Builder builder) {

        builder.addMethod(MethodSpec.methodBuilder("deleteRowById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(int.class)
            .addParameter(ParameterSpec.builder(UUID.class, ID_COLUMN).addModifiers(Modifier.FINAL).build())
            .addCode(RETURN_SQL, CLIENT_FIELD, "DELETE FROM " + tables.file() + " WHERE id = :id")
            .addCode("    .param($S, id).update();\n", ID_COLUMN)
            .build());
    }

    /**
     * The tables the repository works on.
     *
     * @param file    the attachment's file table.
     * @param current the current-upload table, empty when the attachment keeps none.
     */
    record Tables(String file, String current) {}
}
