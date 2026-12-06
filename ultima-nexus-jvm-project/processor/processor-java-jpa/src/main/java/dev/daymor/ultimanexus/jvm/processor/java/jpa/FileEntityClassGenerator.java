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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.io.Serial;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;

/**
 * Generates the {@code {Entity}FileEntity} JPA metadata table that backs
 * an entity's {@code @StoreFile} attachments.
 *
 * <p>
 * For an {@code Invoice} entity carrying {@code @StoreFile}, this generator
 * produces {@code InvoiceFileEntity} — one row per attachment, holding the
 * owning entity's id, the storage key the bytes live under in the active
 * {@code FileStoragePort}, and the file's descriptive metadata (filename,
 * content type, size). The bytes themselves are never stored in the database;
 * only this metadata is, so a listing or a delete never streams the payload.
 * </p>
 *
 * {@snippet :
 *
 * var gen = new FileEntityClassGenerator(new FileEntityGeneratorConfig("com.example", "Invoice",
 *     TypeName.get(UUID.class), "invoice_file", "proc.Name", identityMethodBuilder, false));
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FileEntityClassGenerator {

    /** JPA annotation package. */
    private static final String JPA = "jakarta.persistence";

    /** Suffix for the generated file-metadata entity. */
    private static final String FILE_ENTITY_SUFFIX = "FileEntity";

    /** The annotation member {@code "name"}. */
    private static final String NAME_MEMBER = "name";

    /** The annotation member {@code "value"}. */
    private static final String VALUE_MEMBER = "value";

    /** The annotation member {@code "nullable"}. */
    private static final String NULLABLE_MEMBER = "nullable";

    /** The annotation member {@code "unique"}. */
    private static final String UNIQUE_MEMBER = "unique";

    /** The annotation member {@code "strategy"}. */
    private static final String STRATEGY_MEMBER = "strategy";

    /** JavaPoet field assignment pattern. */
    private static final String FIELD_ASSIGN = "this.$N = $N";

    /** JavaPoet return-field pattern. */
    private static final String RETURN_FIELD = "return $N";

    /** Owner-id field name. */
    private static final String OWNER_ID = "ownerId";

    /** The upload a file belongs to: every file derived from an upload shares its id. */
    private static final String SOURCE_ID = "sourceId";

    /** Storage-key field name. */
    private static final String STORAGE_KEY = "storageKey";

    /** Filename field name. */
    private static final String FILENAME = "filename";

    /** Content-type field name. */
    private static final String CONTENT_TYPE = "contentType";

    /** Size field name. */
    private static final String SIZE = "size";

    /** The checksum of the file's content, for an attachment that deduplicates. */
    private static final String CONTENT_HASH = "contentHash";

    /** The checksum's type: absent for a file stored before the attachment deduplicated. */
    private static final TypeName NULLABLE_TEXT
        = TypeName.get(String.class).annotated(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build());

    /** Code indent. */
    private static final String INDENT = "    ";

    /** The configuration for this generator. */
    private final FileEntityGeneratorConfig config;

    /**
     * Creates a new file-metadata entity generator.
     *
     * @param config the generator configuration.
     */
    public FileEntityClassGenerator(final FileEntityGeneratorConfig config) {

        this.config = config;
    }

    /**
     * Returns the generated file-metadata entity class name.
     *
     * @return the file-metadata entity class name.
     */
    public ClassName fileEntityClassName() {

        return ClassName.get(config.packageName(), config.entitySimpleName() + FILE_ENTITY_SUFFIX);
    }

    /**
     * Generates the file-metadata entity as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName entityType = fileEntityClassName();
        final TypeName idType = TypeName.get(UUID.class);
        final ParameterizedTypeName identifiableType
            = ParameterizedTypeName.get(ClassName.get(Identifiable.class), idType);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(entityType.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(identifiableType)
            .addAnnotation(ClassName.get(JPA, "Entity"))
            .addAnnotation(AnnotationSpec.builder(ClassName.get(JPA, "Table"))
                .addMember(NAME_MEMBER, "$S", config.tableName())
                .build())
            .addAnnotation(generatedAnnotation());

        addSerialVersionUid(builder, entityType.simpleName());
        addIdField(builder);
        addColumnField(builder, config.ownerIdType(), OWNER_ID, false);
        addColumnField(builder, TypeName.get(UUID.class), SOURCE_ID, false);
        // Files with identical bytes share an object, so only an attachment storing each upload apart keeps the key
        // unique.
        addColumnField(builder, TypeName.get(String.class), STORAGE_KEY, !config.contentHash());
        addColumnField(builder, TypeName.get(String.class), FILENAME, false);
        addColumnField(builder, TypeName.get(String.class), CONTENT_TYPE, false);
        addColumnField(builder, TypeName.LONG, SIZE, false);

        if (config.contentHash()) {

            addColumnField(builder, NULLABLE_TEXT, CONTENT_HASH, false, true);
        }

        builder.addMethod(MethodSpec.constructorBuilder().build());
        addAllArgsConstructor(builder);

        addIdGetterOverride(builder, idType);
        addGetter(builder, OWNER_ID, config.ownerIdType());
        addGetter(builder, SOURCE_ID, TypeName.get(UUID.class));
        addGetter(builder, STORAGE_KEY, TypeName.get(String.class));
        addGetter(builder, FILENAME, TypeName.get(String.class));
        addGetter(builder, CONTENT_TYPE, TypeName.get(String.class));
        addGetter(builder, SIZE, TypeName.LONG);

        if (config.contentHash()) {

            addGetter(builder, CONTENT_HASH, NULLABLE_TEXT);
        }

        final AbstractIdentityMethodBuilder identity = config.identityMethodBuilder();
        builder.addMethod(identity.buildEquals())
            .addMethod(identity.buildHashCode())
            .addMethod(identity.buildCompareTo(identifiableType));

        return JavaFile.builder(config.packageName(), builder.build()).indent(INDENT).skipJavaLangImports(true).build();
    }

    private static void addIdField(final TypeSpec.Builder builder) {

        final ClassName generationType = ClassName.get(JPA, "GenerationType");
        builder.addField(FieldSpec.builder(TypeName.get(UUID.class), "id", Modifier.PRIVATE)
            .addAnnotation(ClassName.get(JPA, "Id"))
            .addAnnotation(AnnotationSpec.builder(ClassName.get(JPA, "GeneratedValue"))
                .addMember(STRATEGY_MEMBER, "$T.$L", generationType, "UUID")
                .build())
            .build());
    }

    private static void addColumnField(
        final TypeSpec.Builder builder, final TypeName type, final String field, final boolean unique) {

        addColumnField(builder, type, field, unique, false);
    }

    private static void addColumnField(
        final TypeSpec.Builder builder, final TypeName type, final String field, final boolean unique,
        final boolean nullable) {

        final AnnotationSpec.Builder column = AnnotationSpec.builder(ClassName.get(JPA, "Column"))
            .addMember(NAME_MEMBER, "$S", toSnakeCase(field))
            .addMember(NULLABLE_MEMBER, "$L", nullable);

        if (unique) {

            column.addMember(UNIQUE_MEMBER, "$L", true);
        }
        builder.addField(FieldSpec.builder(type, field, Modifier.PRIVATE).addAnnotation(column.build()).build());
    }

    private void addAllArgsConstructor(final TypeSpec.Builder builder) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(config.ownerIdType(), OWNER_ID)
            .addParameter(TypeName.get(UUID.class), SOURCE_ID)
            .addParameter(TypeName.get(String.class), STORAGE_KEY)
            .addParameter(TypeName.get(String.class), FILENAME)
            .addParameter(TypeName.get(String.class), CONTENT_TYPE)
            .addParameter(TypeName.LONG, SIZE)
            .addStatement(FIELD_ASSIGN, OWNER_ID, OWNER_ID)
            .addStatement(FIELD_ASSIGN, SOURCE_ID, SOURCE_ID)
            .addStatement(FIELD_ASSIGN, STORAGE_KEY, STORAGE_KEY)
            .addStatement(FIELD_ASSIGN, FILENAME, FILENAME)
            .addStatement(FIELD_ASSIGN, CONTENT_TYPE, CONTENT_TYPE)
            .addStatement(FIELD_ASSIGN, SIZE, SIZE);

        if (config.contentHash()) {

            constructor.addParameter(NULLABLE_TEXT, CONTENT_HASH)
                .addStatement(FIELD_ASSIGN, CONTENT_HASH, CONTENT_HASH);
        }
        builder.addMethod(constructor.build());
    }

    private static void addIdGetterOverride(final TypeSpec.Builder builder, final TypeName idType) {

        builder.addMethod(MethodSpec.methodBuilder("getId")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(idType)
            .addStatement(RETURN_FIELD, "id")
            .build());
    }

    private static void addGetter(final TypeSpec.Builder builder, final String field, final TypeName type) {

        builder.addMethod(MethodSpec.methodBuilder("get" + NamingConventions.capitalize(field))
            .addModifiers(Modifier.PUBLIC)
            .returns(type)
            .addStatement(RETURN_FIELD, field)
            .build());
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED)
            .addMember(VALUE_MEMBER, "$S", config.processorName())
            .build();
    }

    private static void addSerialVersionUid(final TypeSpec.Builder builder, final String className) {

        builder.addField(
            FieldSpec.builder(long.class, "serialVersionUID", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .addAnnotation(Serial.class)
                .initializer("$LL", (long) className.hashCode())
                .build());
    }

    private static String toSnakeCase(final String camelCase) {

        final StringBuilder result = new StringBuilder();

        for (int i = 0; i < camelCase.length(); i++) {

            final char ch = camelCase.charAt(i);

            if (Character.isUpperCase(ch) && i > 0) {

                result.append('_');
            }
            result.append(Character.toLowerCase(ch));
        }
        return result.toString();
    }
}
