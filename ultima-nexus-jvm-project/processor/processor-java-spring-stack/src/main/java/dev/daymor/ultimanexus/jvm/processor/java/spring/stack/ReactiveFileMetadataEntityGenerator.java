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

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;

/**
 * Generates the {@code {Entity}FileEntity} R2DBC metadata table that backs an
 * entity's {@code @StoreFile} attachments on the reactive stack.
 *
 * <p>
 * The reactive twin of {@code FileEntityClassGenerator}: it produces the same
 * one-row-per-attachment metadata carrier — the owning entity's id, the storage
 * key the bytes live under, and the file's descriptive metadata — but as a
 * plain Spring Data R2DBC {@code @Table} POJO rather than a JPA {@code @Entity}.
 * The id carries {@code @Id} but no generation strategy: R2DBC does not
 * generate keys, so the generated reactive controller mints the {@code UUID}
 * before the insert. The class uses plain (non-Hibernate-proxy-aware) identity
 * methods, since no ORM proxies a reactive row.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new ReactiveFileMetadataEntityGenerator("com.example", "Dossier", ClassName.get(UUID.class),
 *     "dossier_file", "proc.Name").generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveFileMetadataEntityGenerator {

    /** JavaPoet field-assignment pattern. */
    private static final String FIELD_ASSIGN = "this.$N = $N";

    /** JavaPoet return-field pattern. */
    private static final String RETURN_FIELD = "return $N";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The id field name. */
    private static final String ID = "id";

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

    /** The entity's package. */
    private final String packageName;

    /** The owning entity's simple name. */
    private final String entitySimpleName;

    /** The owning entity's id type. */
    private final TypeName ownerIdType;

    /** The metadata table name. */
    private final String tableName;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** Whether the Spring Data mapping annotations are emitted. */
    private final boolean annotated;

    /** Whether the row carries the checksum of the file's content. */
    private final boolean contentHash;

    /** The plain identity-method builder (no Hibernate-proxy awareness). */
    private final DefaultIdentityMethodBuilder identityMethodBuilder = new DefaultIdentityMethodBuilder();

    /**
     * Creates a generator for the reactive file-metadata entity.
     *
     * @param entityPackage the entity's package.
     * @param entityName    the owning entity's simple name.
     * @param idType        the owning entity's id type.
     * @param table         the metadata table name.
     * @param processor     the canonical processor name written to
     *                      {@code @Generated}.
     */
    ReactiveFileMetadataEntityGenerator(
        final String entityPackage, final String entityName, final TypeName idType, final String table,
        final String processor) {

        this(entityPackage, entityName, idType, table, processor, true);
    }

    /**
     * Creates a generator that optionally omits the Spring Data mapping
     * annotations.
     *
     * <p>
     * jOOQ needs the same plain metadata carrier, but any persistence
     * annotation on the POJO changes how its {@code DefaultRecordMapper}
     * binds columns — since jOOQ 3.20 a Jakarta-annotated POJO is
     * refused outright without an explicit provider SPI. An unannotated
     * POJO maps by member name, which is exactly what the generated
     * column names already match.
     * </p>
     *
     * @param entityPackage      the owning entity's package.
     * @param entityName         the owning entity's simple name.
     * @param idType             the owning entity's boxed id type.
     * @param table              the metadata table name.
     * @param processor          the canonical processor name.
     * @param mappingAnnotations whether to emit the Spring Data
     *                           {@code @Table} / {@code @Id} /
     *                           {@code @Column} annotations.
     */
    ReactiveFileMetadataEntityGenerator(
        final String entityPackage, final String entityName, final TypeName idType, final String table,
        final String processor, final boolean mappingAnnotations) {

        this(entityPackage, entityName, idType, table, processor, mappingAnnotations, false);
    }

    /**
     * Creates a generator whose row optionally carries the checksum of the file's content.
     *
     * @param entityPackage      the owning entity's package.
     * @param entityName         the owning entity's simple name.
     * @param idType             the owning entity's boxed id type.
     * @param table              the metadata table name.
     * @param processor          the canonical processor name.
     * @param mappingAnnotations whether to emit the Spring Data mapping annotations.
     * @param withContentHash    whether the attachment deduplicates, so the row carries a nullable checksum.
     */
    ReactiveFileMetadataEntityGenerator(
        final String entityPackage, final String entityName, final TypeName idType, final String table,
        final String processor, final boolean mappingAnnotations, final boolean withContentHash) {

        this.packageName = entityPackage;
        this.entitySimpleName = entityName;
        this.ownerIdType = idType;
        this.tableName = table;
        this.processorName = processor;
        this.annotated = mappingAnnotations;
        this.contentHash = withContentHash;
    }

    /**
     * Returns the generated reactive file-metadata entity class name.
     *
     * @return the file-metadata entity class name.
     */
    ClassName fileEntityClassName() {

        return ClassName.get(packageName, entitySimpleName + "FileEntity");
    }

    /**
     * Generates the reactive file-metadata entity as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    JavaFile generate() {

        final ClassName entityType = fileEntityClassName();
        final TypeName idType = TypeName.get(UUID.class);
        final ParameterizedTypeName identifiableType
            = ParameterizedTypeName.get(ProcessorClassNames.IDENTIFIABLE, idType);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(entityType.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(identifiableType)
            .addAnnotation(generatedAnnotation());

        if (annotated) {

            builder.addAnnotation(
                AnnotationSpec.builder(ReactiveFileClassNames.TABLE).addMember(VALUE, "$S", tableName).build());
        }

        addSerialVersionUid(builder, entityType.simpleName());
        builder.addField(idField(idType));
        builder.addField(columnField(ownerIdType, OWNER_ID));
        builder.addField(columnField(TypeName.get(UUID.class), SOURCE_ID));
        builder.addField(columnField(TypeName.get(String.class), STORAGE_KEY));
        builder.addField(columnField(TypeName.get(String.class), FILENAME));
        builder.addField(columnField(TypeName.get(String.class), CONTENT_TYPE));
        builder.addField(columnField(TypeName.LONG, SIZE));

        if (contentHash) {

            builder.addField(columnField(NULLABLE_TEXT, CONTENT_HASH));
        }

        builder.addMethod(MethodSpec.constructorBuilder().build());
        addAllArgsConstructor(builder, idType);

        if (!annotated) {

            // The servlet controller — shared with the jOOQ path — constructs the metadata without an
            // id, leaving the repository to mint it. The reactive controller mints it itself and uses
            // the id-carrying form above.
            addWithoutIdConstructor(builder);
        }

        addIdGetterOverride(builder, idType);
        addGetter(builder, OWNER_ID, ownerIdType);
        addGetter(builder, SOURCE_ID, TypeName.get(UUID.class));
        addGetter(builder, STORAGE_KEY, TypeName.get(String.class));
        addGetter(builder, FILENAME, TypeName.get(String.class));
        addGetter(builder, CONTENT_TYPE, TypeName.get(String.class));
        addGetter(builder, SIZE, TypeName.LONG);

        if (contentHash) {

            addGetter(builder, CONTENT_HASH, NULLABLE_TEXT);
        }

        builder.addMethod(identityMethodBuilder.buildEquals())
            .addMethod(identityMethodBuilder.buildHashCode())
            .addMethod(identityMethodBuilder.buildCompareTo(identifiableType));

        return JavaFile.builder(packageName, builder.build()).indent(INDENT).skipJavaLangImports(true).build();
    }

    private FieldSpec idField(final TypeName idType) {

        final FieldSpec.Builder builder = FieldSpec.builder(idType, ID, Modifier.PRIVATE);

        if (annotated) {

            builder.addAnnotation(ReactiveFileClassNames.ID);
        }
        return builder.build();
    }

    private FieldSpec columnField(final TypeName type, final String field) {

        final FieldSpec.Builder builder = FieldSpec.builder(type, field, Modifier.PRIVATE);

        if (annotated) {

            builder.addAnnotation(AnnotationSpec.builder(ReactiveFileClassNames.COLUMN)
                .addMember(VALUE, "$S", NamingConventions.toSnakeCase(field))
                .build());
        }
        return builder.build();
    }

    private void addAllArgsConstructor(final TypeSpec.Builder builder, final TypeName idType) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(idType, ID)
            .addParameter(ownerIdType, OWNER_ID)
            .addParameter(TypeName.get(UUID.class), SOURCE_ID)
            .addParameter(TypeName.get(String.class), STORAGE_KEY)
            .addParameter(TypeName.get(String.class), FILENAME)
            .addParameter(TypeName.get(String.class), CONTENT_TYPE)
            .addParameter(TypeName.LONG, SIZE)
            .addStatement(FIELD_ASSIGN, ID, ID)
            .addStatement(FIELD_ASSIGN, OWNER_ID, OWNER_ID)
            .addStatement(FIELD_ASSIGN, SOURCE_ID, SOURCE_ID)
            .addStatement(FIELD_ASSIGN, STORAGE_KEY, STORAGE_KEY)
            .addStatement(FIELD_ASSIGN, FILENAME, FILENAME)
            .addStatement(FIELD_ASSIGN, CONTENT_TYPE, CONTENT_TYPE)
            .addStatement(FIELD_ASSIGN, SIZE, SIZE);
        addContentHash(constructor);
        builder.addMethod(constructor.build());
    }

    private void addContentHash(final MethodSpec.Builder constructor) {

        if (contentHash) {

            constructor.addParameter(NULLABLE_TEXT, CONTENT_HASH)
                .addStatement(FIELD_ASSIGN, CONTENT_HASH, CONTENT_HASH);
        }
    }

    private void addWithoutIdConstructor(final TypeSpec.Builder builder) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ownerIdType, OWNER_ID)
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
        addContentHash(constructor);
        builder.addMethod(constructor.build());
    }

    private static void addIdGetterOverride(final TypeSpec.Builder builder, final TypeName idType) {

        builder.addMethod(MethodSpec.methodBuilder("getId")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(idType)
            .addStatement(RETURN_FIELD, ID)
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

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build();
    }

    private static void addSerialVersionUid(final TypeSpec.Builder builder, final String className) {

        builder.addField(
            FieldSpec.builder(long.class, "serialVersionUID", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .addAnnotation(Serial.class)
                .initializer("$LL", (long) className.hashCode())
                .build());
    }
}
