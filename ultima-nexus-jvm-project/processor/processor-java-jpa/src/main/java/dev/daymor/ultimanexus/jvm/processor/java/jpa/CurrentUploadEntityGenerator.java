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

import java.util.UUID;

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
 * Generates the JPA mapping of an attachment's current-upload table.
 *
 * <p>
 * An attachment holding one file — or one other attachments are derived from — records, per owner, which
 * upload is current: one row keyed by the owner's id, naming the upload's {@code source_id}. The generated
 * repository claims and moves that row with native SQL, so the mapping exists for the schema alone: an
 * application whose schema Hibernate creates from its entities gets the table the repository writes, exactly
 * as an application running the generated migrations does.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new CurrentUploadEntityGenerator("com.example", "RecordingArtwork", TypeName.get(UUID.class),
 *     "recording_artwork_current", "proc.Name").generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class CurrentUploadEntityGenerator {

    /** JPA annotation package. */
    private static final String JPA = "jakarta.persistence";

    /** Suffix for the generated current-upload entity. */
    private static final String SUFFIX = "CurrentUploadEntity";

    /** The annotation member {@code "name"}. */
    private static final String NAME_MEMBER = "name";

    /** The owner-id field, which is the table's key. */
    private static final String OWNER_ID = "ownerId";

    /** The current upload's id. */
    private static final String SOURCE_ID = "sourceId";

    /** JavaPoet field assignment pattern. */
    private static final String FIELD_ASSIGN = "this.$N = $N";

    /** JavaPoet return-field pattern. */
    private static final String RETURN_FIELD = "return $N";

    /** Code indent. */
    private static final String INDENT = "    ";

    /** The package the entity is generated in. */
    private final String packageName;

    /** The attachment's stem, which names the entity. */
    private final String stem;

    /** The owning entity's id type. */
    private final TypeName ownerIdType;

    /** The current-upload table's name. */
    private final String tableName;

    /** The processor recorded on {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a generator for one attachment's current-upload table.
     *
     * @param packageName   the package the entity is generated in.
     * @param stem          the attachment's stem, such as {@code RecordingArtwork}.
     * @param ownerIdType   the owning entity's id type.
     * @param tableName     the current-upload table's name.
     * @param processorName the processor recorded on {@code @Generated}.
     */
    public CurrentUploadEntityGenerator(
        final String packageName, final String stem, final TypeName ownerIdType, final String tableName,
        final String processorName) {

        this.packageName = packageName;
        this.stem = stem;
        this.ownerIdType = ownerIdType;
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

        final TypeName sourceType = TypeName.get(UUID.class);
        final TypeSpec entity = TypeSpec.classBuilder(className().simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(ClassName.get(JPA, "Entity"))
            .addAnnotation(
                AnnotationSpec.builder(ClassName.get(JPA, "Table")).addMember(NAME_MEMBER, "$S", tableName).build())
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build())
            .addField(FieldSpec.builder(ownerIdType, OWNER_ID, Modifier.PRIVATE)
                .addAnnotation(ClassName.get(JPA, "Id"))
                .addAnnotation(column("owner_id"))
                .build())
            .addField(
                FieldSpec.builder(sourceType, SOURCE_ID, Modifier.PRIVATE).addAnnotation(column("source_id")).build())
            .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PROTECTED).build())
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ownerIdType, OWNER_ID)
                .addParameter(sourceType, SOURCE_ID)
                .addStatement(FIELD_ASSIGN, OWNER_ID, OWNER_ID)
                .addStatement(FIELD_ASSIGN, SOURCE_ID, SOURCE_ID)
                .build())
            .addMethod(getter("getOwnerId", ownerIdType, OWNER_ID))
            .addMethod(getter("getSourceId", sourceType, SOURCE_ID))
            .build();

        return JavaFile.builder(packageName, entity).indent(INDENT).skipJavaLangImports(true).build();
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
            .addStatement(RETURN_FIELD, field)
            .build();
    }
}
