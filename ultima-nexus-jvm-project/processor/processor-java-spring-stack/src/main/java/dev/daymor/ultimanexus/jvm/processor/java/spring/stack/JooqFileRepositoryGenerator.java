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
import java.util.Optional;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;

/**
 * Generates the jOOQ implementation of an entity's
 * {@code {Entity}FileRepository}.
 *
 * <p>
 * {@code @StoreFile}'s metadata repository is declared as a Spring Data
 * interface, which only the JPA backend can satisfy. On the jOOQ
 * backend nothing implements it, so the generated file sub-resource
 * controller asks for a bean that cannot exist. This generator emits
 * the missing implementation against the same {@code Tables} the
 * entity's own jOOQ adapter uses, leaving the repository interface and
 * the controller untouched.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile impl = new JooqFileRepositoryGenerator(packageName, "Track", repoType, entityType, TypeName.get(UUID.class),
 *     "com.example.jooq", "proc.Name").generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStorageCoordinator
 * @since  0.9.0
 */
final class JooqFileRepositoryGenerator {

    /** The simple-name suffix of the generated implementation. */
    private static final String IMPL_SUFFIX = "Impl";

    /** The injected jOOQ {@code DSLContext} field. */
    private static final String DSL_FIELD = "dsl";

    /** The {@code @Generated} annotation's value member. */
    private static final String VALUE_MEMBER = "value";

    /** The indent string for generated code. */
    private static final String INDENT = "    ";

    /** The entity parameter name shared by {@code save} and {@code delete}. */
    private static final String ENTITY_PARAM = "entity";

    /** The generated file entity's owner-id column member. */
    private static final String OWNER_ID_COLUMN = "OWNER_ID";

    /** The generated file entity's id column member. */
    private static final String ID_COLUMN = "ID";

    /** The generated file entity's filename column member, the listing's sort key. */
    private static final String FILENAME_COLUMN = "FILENAME";

    /** The listing method name, matching the ordering the repository interface declares. */
    private static final String LIST_METHOD = "findByOwnerIdOrderByFilenameAsc";

    /** The owner-id parameter name shared by the owner-scoped reads. */
    private static final String OWNER_ID_PARAM = "ownerId";

    /** The owning entity's simple name. */
    private final String entitySimpleName;

    /** The repository interface this implementation fulfils. */
    private final ClassName repositoryType;

    /** The generated file-metadata entity type. */
    private final ClassName fileEntityType;

    /** The owning entity's boxed id type. */
    private final TypeName ownerIdType;

    /** The package holding the code generator's {@code Tables} class. */
    private final String tablesPackage;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** Whether, and how, the attachment follows each owner's current upload. */
    private final AttachmentShape shape;

    JooqFileRepositoryGenerator(
        final String simpleName, final ClassName repository, final ClassName fileEntity, final TypeName ownerId,
        final String tables, final String processor, final AttachmentShape attachment) {

        this.entitySimpleName = simpleName;
        this.repositoryType = repository;
        this.fileEntityType = fileEntity;
        this.ownerIdType = ownerId;
        this.tablesPackage = tables;
        this.processorName = processor;
        this.shape = attachment;
    }

    /**
     * Generates the jOOQ-backed repository implementation.
     *
     * @return the generated Java file.
     */
    JavaFile generate() {

        final ClassName tables = ClassName.get(tablesPackage, "Tables");
        final String table = NamingConventions.toSnakeCase(entitySimpleName).toUpperCase(Locale.ROOT) + "_FILE";

        final TypeSpec.Builder builder = TypeSpec.classBuilder(repositoryType.simpleName() + IMPL_SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(repositoryType)
            .addAnnotation(ClassName.get("org.springframework.stereotype", "Repository"))
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE_MEMBER, "$S", processorName)
                .build())
            .addField(
                FieldSpec.builder(JooqClassNames.DSL_CONTEXT, DSL_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(
                    ParameterSpec.builder(JooqClassNames.DSL_CONTEXT, DSL_FIELD).addModifiers(Modifier.FINAL).build())
                .addStatement("this.$N = $N", DSL_FIELD, DSL_FIELD)
                .build());

        addSave(builder, tables, table);
        addFindByOwnerIdAndId(builder, tables, table);
        addFindByOwnerId(builder, tables, table);
        addDelete(builder, tables, table);

        if (!shape.currentTable().isEmpty()) {

            new JooqCurrentUploadMethods(tables, table, shape.currentTable().toUpperCase(Locale.ROOT), fileEntityType,
                ownerIdType).appendTo(builder, shape.keepsCurrent(), shape.readsCurrent());
        }

        return JavaFile.builder(repositoryType.packageName(), builder.build())
            .indent(INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private void addSave(final TypeSpec.Builder builder, final ClassName tables, final String table) {

        final ClassName uuid = ClassName.get(UUID.class);
        builder.addMethod(MethodSpec.methodBuilder("save")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(fileEntityType)
            .addParameter(ParameterSpec.builder(fileEntityType, ENTITY_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final $T newId = $N.getId() == null ? $T.randomUUID() : $N.getId()", uuid, ENTITY_PARAM,
                uuid, ENTITY_PARAM)
            .addCode("$N.insertInto($T.$L)\n", DSL_FIELD, tables, table)
            .addCode("    .set($T.$L.$L, newId)\n", tables, table, ID_COLUMN)
            .addCode("    .set($T.$L.$L, $N.getOwnerId())\n", tables, table, OWNER_ID_COLUMN, ENTITY_PARAM)
            .addCode("    .set($T.$L.SOURCE_ID, $N.getSourceId())\n", tables, table, ENTITY_PARAM)
            .addCode("    .set($T.$L.STORAGE_KEY, $N.getStorageKey())\n", tables, table, ENTITY_PARAM)
            .addCode("    .set($T.$L.FILENAME, $N.getFilename())\n", tables, table, ENTITY_PARAM)
            .addCode("    .set($T.$L.CONTENT_TYPE, $N.getContentType())\n", tables, table, ENTITY_PARAM)
            .addCode("    .set($T.$L.SIZE, $N.getSize())\n", tables, table, ENTITY_PARAM)
            .addCode(contentHashColumn(tables, table))
            .addStatement("    .execute()")
            .addStatement(
                "return new $T(newId, $N.getOwnerId(), $N.getSourceId(), $N.getStorageKey(), $N.getFilename(), "
                    + "$N.getContentType(), $N.getSize()$L)",
                fileEntityType, ENTITY_PARAM, ENTITY_PARAM, ENTITY_PARAM, ENTITY_PARAM, ENTITY_PARAM, ENTITY_PARAM,
                savedContentHash())
            .build());
    }

    // A deduplicating attachment records the checksum naming the shared object its row points at.
    private CodeBlock contentHashColumn(final ClassName tables, final String table) {

        if (!shape.deduplicated()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of("    .set($T.$L.CONTENT_HASH, $N.getContentHash())\n", tables, table, ENTITY_PARAM);
    }

    private String savedContentHash() {

        if (shape.deduplicated()) {

            return ", " + ENTITY_PARAM + ".getContentHash()";
        }
        return "";
    }

    private void addFindByOwnerIdAndId(final TypeSpec.Builder builder, final ClassName tables, final String table) {

        builder.addMethod(MethodSpec.methodBuilder("findByOwnerIdAndId")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Optional.class), fileEntityType))
            .addParameter(ParameterSpec.builder(ownerIdType, OWNER_ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(ClassName.get(UUID.class), "id").addModifiers(Modifier.FINAL).build())
            .addStatement(
                "return $N.selectFrom($T.$L).where($T.$L.$L.eq(ownerId).and($T.$L.$L.eq(id)))"
                    + ".fetchOptionalInto($T.class)",
                DSL_FIELD, tables, table, tables, table, OWNER_ID_COLUMN, tables, table, ID_COLUMN, fileEntityType)
            .build());
    }

    // Ordered by filename because the row carries no upload time, and an unordered select may
    // answer in any order — which would reshuffle an attachment list on every refresh. Sorting on
    // the one column a reader recognises beats sorting on a random id they cannot see.
    private void addFindByOwnerId(final TypeSpec.Builder builder, final ClassName tables, final String table) {

        builder.addMethod(MethodSpec.methodBuilder(LIST_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), fileEntityType))
            .addParameter(ParameterSpec.builder(ownerIdType, OWNER_ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(
                "return $N.selectFrom($T.$L).where($T.$L.$L.eq(ownerId)).orderBy($T.$L.$L).fetchInto($T.class)",
                DSL_FIELD, tables, table, tables, table, OWNER_ID_COLUMN, tables, table, FILENAME_COLUMN,
                fileEntityType)
            .build());
    }

    private void addDelete(final TypeSpec.Builder builder, final ClassName tables, final String table) {

        builder.addMethod(MethodSpec.methodBuilder("deleteRowById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(int.class)
            .addParameter(ParameterSpec.builder(UUID.class, "id").addModifiers(Modifier.FINAL).build())
            .addStatement("return $N.deleteFrom($T.$L).where($T.$L.$L.eq(id)).execute()", DSL_FIELD, tables, table,
                tables, table, ID_COLUMN)
            .build());
    }
}
