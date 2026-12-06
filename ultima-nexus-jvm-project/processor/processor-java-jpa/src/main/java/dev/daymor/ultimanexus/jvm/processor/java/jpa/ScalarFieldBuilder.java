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

import java.util.List;
import java.util.function.Predicate;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;

/**
 * Builds JPA scalar (non-relationship, non-id) fields for generated
 * entity classes.
 *
 * <p>
 * This builder handles column inference from nullability, enum type
 * detection, embeddable detection, and {@code @Size(max=N)} to
 * {@code @Column(length=N)} propagation. It follows the same
 * package-private utility pattern as {@link IdFieldBuilder} and
 * {@link RelationshipFieldBuilder}.
 * </p>
 *
 * {@snippet :
 *
 * FieldSpec field = ScalarFieldBuilder.build(property, Modifier.PRIVATE);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ScalarFieldBuilder {

    /** The JPA persistence package name. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** The {@code @Column} annotation. */
    private static final ClassName JPA_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "Column");

    /** The {@code @Enumerated} annotation. */
    private static final ClassName JPA_ENUMERATED = ClassName.get(JAKARTA_PERSISTENCE, "Enumerated");

    /** The {@code EnumType} enum. */
    private static final ClassName JPA_ENUM_TYPE = ClassName.get(JAKARTA_PERSISTENCE, "EnumType");

    /** The {@code @Embedded} annotation. */
    private static final ClassName JPA_EMBEDDED = ClassName.get(JAKARTA_PERSISTENCE, "Embedded");

    /** The {@code @Size} annotation from Jakarta Validation. */
    private static final ClassName JAKARTA_SIZE = ClassName.get("jakarta.validation.constraints", "Size");

    /** The annotation member name {@code "value"}. */
    private static final String VALUE_MEMBER = "value";

    /** The JavaPoet type+literal format {@code "$T.$L"}. */
    private static final String TYPE_LITERAL_FORMAT = "$T.$L";

    private ScalarFieldBuilder() {}

    /**
     * Builds a JPA scalar field from a property descriptor and a
     * typed options record — the single entry point.
     *
     * @param  property    the property descriptor
     * @param  fieldAccess the field access modifier
     * @param  options     the scalar-field options
     * @return             the generated field spec
     */
    static FieldSpec build(
        final PropertyDescriptor property, final Modifier fieldAccess, final ScalarFieldOptions options) {

        return buildBuilder(property, fieldAccess, options).build();
    }

    /**
     * Builds a JPA scalar-field {@link FieldSpec.Builder} from a
     * property descriptor and a typed options record — same logic
     * as {@link #build(PropertyDescriptor, Modifier, ScalarFieldOptions)}
     * but returns the mutable builder so the caller can dispatch SPI
     * hooks (e.g., Hibernate's {@code @NaturalId} emission) before
     * building the final {@link FieldSpec}.
     *
     * @param  property    the property descriptor
     * @param  fieldAccess the field access modifier
     * @param  options     the scalar-field options
     * @return             the field-spec builder
     */
    static FieldSpec.Builder buildBuilder(
        final PropertyDescriptor property, final Modifier fieldAccess, final ScalarFieldOptions options) {

        return buildInternal(property, fieldAccess, options);
    }

    /**
     * Builds a JPA scalar field from a property descriptor,
     * optionally including column-level {@code CHECK}
     * constraints and business-key markers.
     *
     * <p>
     * Infers {@code @Column(nullable = false)} from non-nullable
     * properties, {@code @Enumerated(EnumType.STRING)} from enum
     * properties, {@code @Embedded} from embeddable properties, and
     * {@code @Column(length = N)} from {@code @Size(max = N)}.
     * User-provided annotations always take precedence. When
     * {@code isBusinessKey} is true, the backend-specific
     * natural-key annotation is appended later via the SPI
     * scalar-field hook; when {@code autoUnique} is also true
     * (single-field natural key), {@code @Column(unique = true)} is
     * added here.
     * </p>
     *
     * <p>
     * When a registered extension reports the property as carrying a
     * <em>virtual-column</em> annotation (for example a Hibernate
     * {@code @Formula} SQL expression), all column-level inferences
     * are skipped. A virtual column is a read-only attribute backed
     * by a SQL expression, so emitting {@code @Column},
     * {@code @Embedded}, {@code @Enumerated}, or a natural-key
     * marker would either be invalid or silently ignored by the
     * backend. The virtual-column annotation itself is propagated
     * unchanged.
     * </p>
     *
     * {@snippet :
     *
     * List<String> warnings = new ArrayList<>();
     * ScalarFieldOptions options = new ScalarFieldOptions(checks, true, true, warnings);
     * FieldSpec field = ScalarFieldBuilder.build(property, Modifier.PRIVATE, options);
     * entityBuilder.addField(field);
     * // warnings.forEach(w -> messager.printMessage(Kind.WARNING, w, sourceElement));
     * }
     *
     * <p>
     * When a virtual-column field also carries conflicting intent —
     * a business-key marker, an embeddable type, or an enum type —
     * the conflicting inference is suppressed <em>and</em> a
     * diagnostic warning is appended to {@code warnings}. These
     * conflicts almost always indicate user error (a computed
     * read-only value cannot serve as a natural key, an embedded
     * value, or an enum column), and the caller is expected to
     * surface them via the compiler's {@code Messager} so the
     * developer sees them in the build output.
     * </p>
     *
     * @param  property    the property descriptor
     * @param  fieldAccess the field access modifier
     * @param  options     the scalar-field options (column checks,
     *                     business-key / auto-unique flags, warnings
     *                     sink, SPI-driven scalar-inference
     *                     suppression predicate)
     * @return             the generated field spec
     */
    @SuppressWarnings({
        "PMD.CognitiveComplexity", "PMD.CyclomaticComplexity", "PMD.NPathComplexity"
    })
    private static FieldSpec.Builder buildInternal(
        final PropertyDescriptor property, final Modifier fieldAccess, final ScalarFieldOptions options) {

        final List<SchemaConfig.CheckConstraintDefinition> columnChecks = options.columnChecks();
        final boolean isBusinessKey = options.isBusinessKey();
        final boolean autoUnique = options.autoUnique();
        final List<String> warnings = options.warnings();
        final Predicate<AnnotationSpec> virtualColumnPredicate = options.scalarInferenceSuppressors();

        final FieldSpec.Builder fieldBuilder = FieldSpec.builder(property.type(), property.fieldName(), fieldAccess);

        boolean hasEnumerated = false;
        boolean hasEmbedded = false;
        boolean hasVirtualColumn = false;
        int sizeMax = -1;
        String secondaryTable = "";
        @Nullable
        AnnotationSpec userColumn = null;

        for (final AnnotationSpec annotation: property.annotations()) {

            if (AnnotationSpecs.hasSimpleName(annotation, JPA_COLUMN)) {

                userColumn = annotation;
                continue;
            }

            if (AnnotationSpecs.hasSimpleName(annotation, JPA_ENUMERATED)) {

                hasEnumerated = true;
            }

            if (AnnotationSpecs.hasSimpleName(annotation, JPA_EMBEDDED)) {

                hasEmbedded = true;
            }

            if (virtualColumnPredicate.test(annotation)) {

                hasVirtualColumn = true;
            }

            if (AnnotationSpecs.hasSimpleName(annotation, JAKARTA_SIZE)) {

                sizeMax = StringColumnLength.sizeMax(annotation);
            }

            if (AnnotationSpecs.hasSimpleName(annotation, ProcessorClassNames.FRAMEWORK_IN_SECONDARY_TABLE)) {

                secondaryTable = AnnotationSpecs.stringValue(annotation);
                continue;
            }
            fieldBuilder.addAnnotation(annotation);
        }

        if (isBusinessKey && hasVirtualColumn) {

            warnings.add(virtualColumnConflictWarning(property.fieldName(), "@BusinessKey",
                "a virtual-column attribute is read-only and cannot serve as a natural key"));
        }
        // The natural-key annotation itself is contributed by the
        // backend's SPI extension on the scalar-field hook so
        // vendor annotations stay out of the plain-JPA emission.

        final boolean embedded = property.isEmbeddable() || property.isAutoEmbeddable();

        if (embedded && hasVirtualColumn) {

            warnings.add(virtualColumnConflictWarning(property.fieldName(), "an embeddable type",
                "a virtual-column expression returns a scalar SQL value and cannot populate an embedded object"));
        } else if (embedded && !hasEmbedded) {

            fieldBuilder.addAnnotation(JPA_EMBEDDED);
        }

        if (property.isEnum() && hasVirtualColumn) {

            warnings.add(virtualColumnConflictWarning(property.fieldName(), "an enum type",
                "the virtual-column SQL expression must return the enum's stored representation directly"));
        } else if (property.isEnum() && !hasEnumerated) {

            fieldBuilder.addAnnotation(AnnotationSpec.builder(JPA_ENUMERATED)
                .addMember(VALUE_MEMBER, TYPE_LITERAL_FORMAT, JPA_ENUM_TYPE, "STRING")
                .build());
        }

        if (hasVirtualColumn && !secondaryTable.isEmpty()) {

            warnings.add(virtualColumnConflictWarning(property.fieldName(), "@InSecondaryTable",
                "a virtual column is a read-only SQL expression; "
                    + "secondary-table routing applies to stored columns only"));
        }

        if (userColumn != null) {

            fieldBuilder.addAnnotation(ColumnAnnotationFactory.withSecondaryTable(userColumn, secondaryTable));
        } else if (!embedded && !hasVirtualColumn) {

            final AnnotationSpec inferredColumn
                = ColumnAnnotationFactory.buildInferred(property, autoUnique, sizeMax, columnChecks, secondaryTable);

            if (inferredColumn != null) {

                fieldBuilder.addAnnotation(inferredColumn);
            }
        }
        return fieldBuilder;
    }

    private static String virtualColumnConflictWarning(
        final String fieldName, final String conflictingIntent, final String rationale) {

        return "Virtual-column annotation on field '"
            + fieldName
            + "' conflicts with "
            + conflictingIntent
            + "; the conflicting inference has been suppressed ("
            + rationale
            + "). Remove either the virtual-column annotation or the conflicting annotation / type.";
    }
}
