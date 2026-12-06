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
import java.util.List;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.SerialVersionUidGenerator;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * Generates a JPA {@code @Embeddable} class from a list of
 * property descriptors.
 *
 * <p>
 * This generator produces a simple embeddable value object with
 * private fields, public getters, a protected no-arg constructor for the
 * persistence provider, and a public all-args constructor so a mapper in
 * another package can populate the immutable type. It is used for two
 * scenarios:
 * </p>
 * <ul>
 * <li><b>Auto-detected embeddables</b>: when a property type is
 * a user record/class without {@code @Embeddable}, the generator
 * creates a JPA-annotated counterpart
 * (e.g., {@code Address} → {@code AddressEmbeddable}).</li>
 * <li><b>{@code @ValueObject} grouping</b>: when scalar fields
 * are grouped via {@code @ValueObject("address")}, the generator
 * creates the embeddable class from the grouped fields
 * (e.g., {@code Address} with fields street, city, zipCode).</li>
 * </ul>
 *
 * {@snippet :
 *
 * EmbeddableClassGenerator gen = new EmbeddableClassGenerator("com.example", "AddressEmbeddable", properties, "proc");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EmbeddableClassGenerator {

    /** The JPA annotation package the emitted mappings come from. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /**
     * The JPA {@code @Embeddable} annotation.
     */
    private static final ClassName JPA_EMBEDDABLE = ClassName.get(JAKARTA_PERSISTENCE, "Embeddable");

    /** The JPA column annotation, used to detect a mapping the user already declared. */
    private static final ClassName JPA_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "Column");

    /**
     * The JavaPoet return statement pattern.
     */
    private static final String RETURN_STATEMENT = "return $L";

    /**
     * The package name for the generated class.
     */
    private final String packageName;

    /**
     * The simple name of the generated class.
     */
    private final String className;

    /**
     * The properties to include as fields.
     */
    private final List<PropertyDescriptor> properties;

    /**
     * The processor canonical name for {@code @Generated}.
     */
    private final String processorCanonicalName;

    /**
     * Additional class-level annotations (from
     * {@code @ValueObject(classAnnotations)}).
     */
    private final List<AnnotationSpec> classAnnotations;

    /**
     * Per-field {@link ElementCollectionDescriptor} entries for
     * record components classified as nested
     * {@code @ElementCollection}s (empty when none).
     */
    private final Map<String, ElementCollectionDescriptor> elementCollections;

    /**
     * The owner entity's table name (snake_case) — required when
     * any nested {@code @ElementCollection} is emitted so
     * {@code @CollectionTable} / {@code @JoinColumn} can default to
     * the owner's identity column. {@code null} when no nested
     * element-collection is present.
     */
    @Nullable
    private final String ownerTableName;

    /**
     * Creates a new embeddable class generator.
     *
     * {@snippet :
     *
     * EmbeddableClassGenerator gen = new EmbeddableClassGenerator(pkg, name, properties, processor, classAnnotations,
     *     elementCollections, ownerTableName);
     * }
     *
     * @param packageName            the package name
     * @param className              the simple class name
     * @param properties             the properties
     * @param processorCanonicalName the processor name
     * @param classAnnotations       extra class-level annotations
     * @param elementCollections     per-field element-collection
     *                               descriptors (empty when no
     *                               nested {@code @ElementCollection}
     *                               is present)
     * @param ownerTableName         the owner entity's table name in
     *                               snake_case (used by
     *                               {@code @CollectionTable} /
     *                               {@code @JoinColumn} defaults);
     *                               may be {@code null} when no
     *                               nested element-collection is
     *                               present
     */
    public EmbeddableClassGenerator(
        final String packageName, final String className, final List<PropertyDescriptor> properties,
        final String processorCanonicalName, final List<AnnotationSpec> classAnnotations,
        final Map<String, ElementCollectionDescriptor> elementCollections, final @Nullable String ownerTableName) {

        this.packageName = packageName;
        this.className = className;
        this.properties = List.copyOf(properties);
        this.processorCanonicalName = processorCanonicalName;
        this.classAnnotations = List.copyOf(classAnnotations);
        this.elementCollections = Map.copyOf(elementCollections);
        this.ownerTableName = ownerTableName;
    }

    /**
     * Generates the {@code @Embeddable} class as a
     * {@link JavaFile}.
     *
     * @return the generated Java file
     */
    public JavaFile generate() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(className)
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(java.io.Serializable.class)
            .addAnnotation(JPA_EMBEDDABLE)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember("value", "$S", processorCanonicalName)
                .build());

        for (final AnnotationSpec extra: classAnnotations) {

            builder.addAnnotation(extra);
        }

        final String qualifiedName = packageName + "." + className;
        final long serialVersionUid
            = SerialVersionUidGenerator.compute(qualifiedName, ClassName.get(packageName, className), properties);

        builder.addField(
            FieldSpec.builder(long.class, "serialVersionUID", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .addAnnotation(Serial.class)
                .initializer("$LL", serialVersionUid)
                .build());

        builder.addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PROTECTED).build());

        addAllArgsConstructor(builder);

        for (final PropertyDescriptor property: properties) {

            builder.addField(buildField(property));
        }

        for (final PropertyDescriptor property: properties) {

            addGetter(builder, property);
        }

        return JavaFile.builder(packageName, builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private FieldSpec buildField(final PropertyDescriptor property) {

        final ElementCollectionDescriptor descriptor = elementCollections.get(property.fieldName());

        if (descriptor != null && ownerTableName != null) {

            return ElementCollectionFieldBuilder.build(property, descriptor, ownerTableName, Modifier.PRIVATE);
        }
        final FieldSpec.Builder fieldBuilder
            = FieldSpec.builder(property.type(), property.fieldName(), Modifier.PRIVATE);
        boolean declaresColumn = false;

        for (final AnnotationSpec annotation: property.annotations()) {

            fieldBuilder.addAnnotation(annotation);
            declaresColumn = declaresColumn || JPA_COLUMN.equals(annotation.type);
        }

        if (!declaresColumn) {

            final AnnotationSpec quoting = ColumnAnnotationFactory.quotingColumnFor(property.fieldName());

            if (quoting != null) {

                fieldBuilder.addAnnotation(quoting);
            }
        }
        return fieldBuilder.build();
    }

    private static void addGetter(final TypeSpec.Builder builder, final PropertyDescriptor property) {

        final String getterName = GetterNames.toGetterName(property.fieldName(), property.type());

        final MethodSpec.Builder getterBuilder
            = MethodSpec.methodBuilder(getterName).addModifiers(Modifier.PUBLIC).returns(property.type());

        for (final AnnotationSpec annotation: property.annotations()) {

            getterBuilder.addAnnotation(annotation);
        }

        getterBuilder.addStatement(RETURN_STATEMENT, property.fieldName());
        builder.addMethod(getterBuilder.build());
    }

    private void addAllArgsConstructor(final TypeSpec.Builder builder) {

        if (properties.isEmpty()) {

            return;
        }

        // Public rather than package-private: a mapper in another package has to be able to build the
        // embeddable. The type is immutable and exposes no setter, so construction is the only way to
        // populate it, and a mapper that cannot reach the constructor cannot write the grouped fields
        // at all.
        final MethodSpec.Builder ctorBuilder = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        for (final PropertyDescriptor property: properties) {

            ctorBuilder.addParameter(property.type(), property.fieldName());
            ctorBuilder.addStatement("this.$L = $L", property.fieldName(), property.fieldName());
        }
        builder.addMethod(ctorBuilder.build());
    }
}
