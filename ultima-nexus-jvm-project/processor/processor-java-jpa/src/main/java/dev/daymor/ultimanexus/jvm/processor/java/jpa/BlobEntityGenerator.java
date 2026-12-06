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

import java.io.Serializable;
import java.util.Objects;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Generates the JPA mapping of a deduplicating attachment's ledger table.
 *
 * <p>
 * An attachment declaring {@code dedupe = CHECKSUM} keeps one row per distinct content: the checksum that is its
 * key, the storage key of the object holding the content and how many files reference it. The framework's ledger
 * reads and writes the table with plain SQL, so the mapping exists for the schema alone: an application whose
 * schema Hibernate creates from its entities gets the table the ledger writes, exactly as an application running
 * the generated migrations does.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file
 *     = new BlobEntityGenerator("com.example", "TrackAudio", "track_audio_file_blob", "proc.Name").generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class BlobEntityGenerator {

    /** JPA annotation package. */
    private static final String JPA = "jakarta.persistence";

    /** Suffix for the generated ledger entity. */
    private static final String SUFFIX = "BlobEntity";

    /** The annotation member {@code "value"}. */
    private static final String VALUE_MEMBER = "value";

    /** The annotation member {@code "name"}. */
    private static final String NAME_MEMBER = "name";

    /** The checksum field, which is the table's key. */
    private static final String CONTENT_HASH = "contentHash";

    /** The tenant field, the first part of a per-tenant ledger's key. */
    private static final String TENANT_ID = "tenantId";

    /** The column holding the tenant. */
    private static final String TENANT_COLUMN = "tenant_id";

    /** The name of the nested composite key of a per-tenant ledger. */
    private static final String KEY = "Key";

    /** The storage-key field. */
    private static final String STORAGE_KEY = "storageKey";

    /** The reference-count field. */
    private static final String REFS = "refs";

    /** JavaPoet field assignment pattern. */
    private static final String FIELD_ASSIGN = "this.$N = $N";

    /** The package the entity is generated in. */
    private final String packageName;

    /** The attachment's stem, which names the entity. */
    private final String stem;

    /** The ledger table's name. */
    private final String tableName;

    /** Whether the ledger holds one row per tenant and checksum: its key is both. */
    private final boolean perTenant;

    /** The processor recorded on {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a generator for one attachment's ledger table.
     *
     * @param packageName   the package the entity is generated in.
     * @param stem          the attachment's stem, such as {@code TrackAudio}.
     * @param tableName     the ledger table's name.
     * @param processorName the processor recorded on {@code @Generated}.
     */
    public BlobEntityGenerator(
        final String packageName, final String stem, final String tableName, final String processorName) {

        this(packageName, stem, tableName, processorName, false);
    }

    /**
     * Creates a generator for one attachment's ledger table.
     *
     * <p>
     * The ledger of a row-level {@code @TenantScoped} entity's attachment is one per tenant: its key is the tenant
     * and the checksum, so two tenants uploading the same bytes never share a row.
     * </p>
     *
     * @param packageName   the package the entity is generated in.
     * @param stem          the attachment's stem, such as {@code TrackAudio}.
     * @param tableName     the ledger table's name.
     * @param processorName the processor recorded on {@code @Generated}.
     * @param perTenant     whether the table has a {@code tenant_id} column that is part of its key.
     */
    public BlobEntityGenerator(
        final String packageName, final String stem, final String tableName, final String processorName,
        final boolean perTenant) {

        this.perTenant = perTenant;
        this.packageName = packageName;
        this.stem = stem;
        this.tableName = tableName;
        this.processorName = processorName;
    }

    /**
     * Returns the generated entity's class name.
     *
     * @return the class name.
     */
    public ClassName className() {

        return ClassName.get(packageName, stem + SUFFIX);
    }

    /**
     * Generates the entity.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final TypeName text = TypeName.get(String.class);
        final TypeSpec.Builder entity = TypeSpec.classBuilder(className().simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(ClassName.get(JPA, "Entity"))
            .addAnnotation(
                AnnotationSpec.builder(ClassName.get(JPA, "Table")).addMember(NAME_MEMBER, "$S", tableName).build())
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE_MEMBER, "$S", processorName)
                .build());

        if (perTenant) {

            entity
                .addAnnotation(AnnotationSpec.builder(ClassName.get(JPA, "IdClass"))
                    .addMember(VALUE_MEMBER, "$T.class", className().nestedClass(KEY))
                    .build())
                .addType(keyType(text))
                .addField(FieldSpec.builder(text, TENANT_ID, Modifier.PRIVATE)
                    .addAnnotation(ClassName.get(JPA, "Id"))
                    .addAnnotation(column(TENANT_COLUMN))
                    .build());
        }
        entity.addField(idField(text))
            .addField(
                FieldSpec.builder(text, STORAGE_KEY, Modifier.PRIVATE).addAnnotation(column("storage_key")).build())
            .addField(FieldSpec.builder(TypeName.INT, REFS, Modifier.PRIVATE).addAnnotation(column(REFS)).build())
            .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PROTECTED).build())
            .addMethod(constructor(text))
            .addMethod(getter("getContentHash", text, CONTENT_HASH))
            .addMethod(getter("getStorageKey", text, STORAGE_KEY))
            .addMethod(getter("getRefs", TypeName.INT, REFS));

        if (perTenant) {

            entity.addMethod(getter("getTenantId", text, TENANT_ID));
        }
        return JavaFile.builder(packageName, entity.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private static FieldSpec idField(final TypeName text) {

        return FieldSpec.builder(text, CONTENT_HASH, Modifier.PRIVATE)
            .addAnnotation(ClassName.get(JPA, "Id"))
            .addAnnotation(column("content_hash"))
            .build();
    }

    // The key of a tenant's ledger row: the composite class JPA's @IdClass names. Its fields are named like the
    // entity's @Id fields, it has the public no-argument constructor the provider needs, a constructor writing both
    // fields, and the value equality.
    private static TypeSpec keyType(final TypeName text) {

        return TypeSpec.classBuilder(KEY)
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
            .addSuperinterface(Serializable.class)
            .addField(
                FieldSpec.builder(long.class, "serialVersionUID", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                    .initializer("1L")
                    .build())
            .addField(FieldSpec.builder(text, TENANT_ID, Modifier.PRIVATE).build())
            .addField(FieldSpec.builder(text, CONTENT_HASH, Modifier.PRIVATE).build())
            .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC).build())
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(text, TENANT_ID)
                .addParameter(text, CONTENT_HASH)
                .addStatement(FIELD_ASSIGN, TENANT_ID, TENANT_ID)
                .addStatement(FIELD_ASSIGN, CONTENT_HASH, CONTENT_HASH)
                .build())
            .addMethod(MethodSpec.methodBuilder("equals")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(boolean.class)
                .addParameter(Object.class, "other")
                .addStatement("return other instanceof $L key && $T.equals($N, key.$N) && $T.equals($N, key.$N)", KEY,
                    Objects.class, TENANT_ID, TENANT_ID, Objects.class, CONTENT_HASH, CONTENT_HASH)
                .build())
            .addMethod(MethodSpec.methodBuilder("hashCode")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(int.class)
                .addStatement("return $T.hash($N, $N)", Objects.class, TENANT_ID, CONTENT_HASH)
                .build())
            .build();
    }

    private MethodSpec constructor(final TypeName text) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        if (perTenant) {

            constructor.addParameter(text, TENANT_ID).addStatement(FIELD_ASSIGN, TENANT_ID, TENANT_ID);
        }
        return constructor.addParameter(text, CONTENT_HASH)
            .addParameter(text, STORAGE_KEY)
            .addParameter(TypeName.INT, REFS)
            .addStatement(FIELD_ASSIGN, CONTENT_HASH, CONTENT_HASH)
            .addStatement(FIELD_ASSIGN, STORAGE_KEY, STORAGE_KEY)
            .addStatement(FIELD_ASSIGN, REFS, REFS)
            .build();
    }

    private static AnnotationSpec column(final String name) {

        return AnnotationSpec.builder(ClassName.get(JPA, "Column"))
            .addMember(NAME_MEMBER, "$S", name)
            .addMember("nullable", "$L", false)
            .build();
    }

    private static MethodSpec getter(final String name, final TypeName type, final String field) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(type)
            .addStatement("return $N", field)
            .build();
    }
}
