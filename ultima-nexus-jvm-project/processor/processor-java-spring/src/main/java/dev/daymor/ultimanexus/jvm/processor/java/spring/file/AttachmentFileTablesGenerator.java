/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Generates the bean that says where one {@code @StoreFile} attachment records its storage keys.
 *
 * <p>
 * A reconciliation of the store with the database (the {@code files reconcile} command) needs to know, for every
 * attachment, the bucket its files go to and the tables whose rows name them. The generator already knows both, so
 * it publishes them as one {@code AttachmentFileTables} bean per attachment rather than leaving an administrator to
 * list table names by hand: the file table, and for an attachment storing identical content once also the ledger of
 * the objects it shares.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile tables
 *     = new AttachmentFileTablesGenerator(type, "Recording", "recording", "recording_file", "", name).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    FileAttachmentsGenerator
 * @since  0.9.0
 */
public final class AttachmentFileTablesGenerator {

    /** The suffix of the generated class. */
    public static final String SUFFIX = "FileTables";

    /** The annotation member {@code "value"}. */
    private static final String VALUE_MEMBER = "value";

    /** Returns a literal. */
    private static final String RETURN_LITERAL = "return $L";

    /** Returns a string. */
    private static final String RETURN_TEXT = "return $S";

    /** The column holding a file row's identity. */
    private static final String ID_COLUMN = "id";

    /** The column holding a file row's owner. */
    private static final String OWNER_COLUMN = "owner_id";

    /** The column holding a storage key. */
    private static final String KEY_COLUMN = "storage_key";

    /** The column holding a shared object's content hash. */
    private static final String HASH_COLUMN = "content_hash";

    /** The generated class. */
    private final ClassName type;

    /** The attachment's name for reports. */
    private final String attachment;

    /** The bucket its files go to. */
    private final String bucket;

    /** The table of its file rows. */
    private final String fileTable;

    /** The ledger of shared objects, or empty. */
    private final String blobTable;

    /** The processor name for the generated annotation. */
    private final String processorName;

    /** How the owning entity's tenants share the tables. */
    private final AttachmentShape.Tenancy tenancy;

    /**
     * Creates the generator.
     *
     * @param type          the generated class.
     * @param attachment    the attachment's name for reports.
     * @param bucket        the bucket its files go to.
     * @param fileTable     the table of its file rows.
     * @param blobTable     the ledger of shared objects, or empty when the attachment does not deduplicate.
     * @param processorName the processor name for the generated annotation.
     */
    public AttachmentFileTablesGenerator(
        final ClassName type, final String attachment, final String bucket, final String fileTable,
        final String blobTable, final String processorName) {

        this(type, attachment, bucket, fileTable, blobTable, processorName, AttachmentShape.Tenancy.NONE);
    }

    /**
     * Creates the generator.
     *
     * @param type          the generated class.
     * @param attachment    the attachment's name for reports.
     * @param bucket        the bucket its files go to.
     * @param fileTable     the table of its file rows.
     * @param blobTable     the ledger of shared objects, or empty when the attachment does not deduplicate.
     * @param processorName the processor name for the generated annotation.
     * @param tenancy       how the owning entity's tenants share the tables: under the schema strategy every tenant
     *                      keeps them in a schema of its own, and under the row-level strategy the ledger of shared
     *                      objects holds one row per tenant and checksum.
     */
    public AttachmentFileTablesGenerator(
        final ClassName type, final String attachment, final String bucket, final String fileTable,
        final String blobTable, final String processorName, final AttachmentShape.Tenancy tenancy) {

        this.tenancy = tenancy;
        this.type = type;
        this.attachment = attachment;
        this.bucket = bucket;
        this.fileTable = fileTable;
        this.blobTable = blobTable;
        this.processorName = processorName;
    }

    /**
     * Names the generated class of an attachment.
     *
     * @param  packageName the entity's package.
     * @param  stem        the attachment's type-name stem.
     * @return             the generated class.
     */
    public static ClassName typeOf(final String packageName, final String stem) {

        return ClassName.get(packageName, stem + SUFFIX);
    }

    /**
     * Generates the bean.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(type.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(SpringFileClassNames.ATTACHMENT_FILE_TABLES)
            .addAnnotation(SpringFileClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE_MEMBER, "$S", processorName)
                .build())
            .addJavadoc("Says where the storage keys of the {@code $L} attachment are recorded, for the "
                + "reconciliation of the store with the database.\n", attachment)
            .addMethod(constant("attachment", ClassName.get(String.class), attachment))
            .addMethod(constant("bucket", ClassName.get(String.class), bucket))
            .addMethod(MethodSpec.methodBuilder("tables")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(ClassName.get(List.class), SpringFileClassNames.FILE_KEY_TABLE))
                .addStatement(RETURN_LITERAL, tables())
                .build());

        if (tenancy == AttachmentShape.Tenancy.SCHEMA) {

            builder.addMethod(constant("perTenantSchema", TypeName.BOOLEAN, true));
        }

        return JavaFile.builder(type.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private CodeBlock tables() {

        final CodeBlock.Builder tables = CodeBlock.builder()
            .add("$T.of(new $T($S, $S, $S, $S)", List.class, SpringFileClassNames.FILE_KEY_TABLE, fileTable, ID_COLUMN,
                OWNER_COLUMN, KEY_COLUMN);

        if (!blobTable.isEmpty()) {

            tables.add(", new $T($S, $S, null, $S)", SpringFileClassNames.FILE_KEY_TABLE, blobTable, ledgerId(),
                KEY_COLUMN);
        }
        return tables.add(")").build();
    }

    // A row-level tenant's ledger holds one row per tenant and checksum, so the checksum alone does not tell its rows
    // apart; the storage key of the object does, and a reading by id pages through every row.
    private String ledgerId() {

        if (tenancy == AttachmentShape.Tenancy.ROW_LEVEL) {

            return KEY_COLUMN;
        }
        return HASH_COLUMN;
    }

    private static MethodSpec constant(final String name, final ClassName returns, final String value) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returns)
            .addStatement(RETURN_TEXT, value)
            .build();
    }

    private static MethodSpec constant(final String name, final TypeName returns, final boolean value) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returns)
            .addStatement(RETURN_LITERAL, value)
            .build();
    }
}
