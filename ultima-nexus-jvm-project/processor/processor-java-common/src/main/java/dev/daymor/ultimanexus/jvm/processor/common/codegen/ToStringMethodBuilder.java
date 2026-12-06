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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Builds an overridden {@code toString()} {@link MethodSpec} that
 * routes every field through
 * {@code SafeToStringWriter} so the rendered string honours
 * {@code @Masked}, summarises collections by size, and breaks
 * bidirectional cycles by emitting only the related entity's id.
 *
 * <p>
 * The builder is consumed by entity and DTO generators: it
 * receives the generated class name, an optional id property, and
 * the source-order property list. Each property is mapped to one
 * of the writer's {@code field} / {@code maskedField} /
 * {@code collectionField} / {@code mapField} /
 * {@code relationshipField} calls based on its descriptor shape.
 * </p>
 *
 * {@snippet :
 *
 * MethodSpec toString = ToStringMethodBuilder.build("EmployeeEntity", "id", idType, properties);
 *
 * builder.addMethod(toString);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ToStringMethodBuilder {

    /** Simple-name suffix stripped when reading a {@code .class} literal from an annotation member. */
    private static final String CLASS_LITERAL_SUFFIX = ".class";

    /** Top-level Java collection / map FQNs whose {@code toString} would dump every element. */
    private static final List<String> COLLECTION_FQNS
        = List.of("java.util.Collection", "java.util.List", "java.util.Set", "java.util.Queue", "java.util.Deque");

    /** Top-level Java map FQN. */
    private static final String MAP_FQN = "java.util.Map";

    /** Sentinel constant on {@code MaskFunction} marking "no custom strategy". */
    private static final String NONE_SENTINEL_FQN = "dev.daymor.ultimanexus.jvm.annotation.MaskFunction.None";

    /** {@code @Masked.custom()} attribute name. */
    private static final String CUSTOM_MEMBER = "custom";

    /** {@code @Masked.strategy()} attribute name. */
    private static final String STRATEGY_MEMBER = "strategy";

    /** Default {@code MaskStrategy} constant when none is given. */
    private static final String DEFAULT_STRATEGY = "FULL";

    /** JavaPoet pattern emitting {@code .field("name", name)}. */
    private static final String FIELD_PATTERN = ".field($S, $L)\n";

    /** JavaPoet pattern emitting {@code .collectionField("name", name)}. */
    private static final String COLLECTION_PATTERN = ".collectionField($S, $L)\n";

    /** JavaPoet pattern emitting {@code .mapField("name", name)}. */
    private static final String MAP_PATTERN = ".mapField($S, $L)\n";

    private ToStringMethodBuilder() {

        // Not instantiable
    }

    /**
     * Builds the {@code toString()} method.
     *
     * @param  className   the simple name to render at the start
     *                     of the rendered string
     * @param  idFieldName the id field name, or {@code null} if
     *                     the type has no id field
     * @param  idType      the id type, or {@code null} if no id
     *                     field
     * @param  properties  the ordered property list (id excluded)
     * @return             a public, {@link Override}-annotated
     *                     {@code String toString()} method spec
     */
    public static MethodSpec build(
        final String className, final @Nullable String idFieldName, final @Nullable TypeName idType,
        final List<PropertyDescriptor> properties) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("toString")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class);

        final CodeBlock.Builder body = CodeBlock.builder()
            .add("return $T.of($S)\n", ProcessorClassNames.SAFE_TO_STRING_WRITER, className)
            .indent();

        if (idFieldName != null && idType != null) {

            body.add(FIELD_PATTERN, idFieldName, idFieldName);
        }

        for (final PropertyDescriptor property: properties) {

            appendPropertyCall(body, property);
        }
        body.add(".build();\n").unindent();
        method.addCode(body.build());
        return method.build();
    }

    private static void appendPropertyCall(final CodeBlock.Builder body, final PropertyDescriptor property) {

        final String fieldName = property.fieldName();

        if (property.isRelationship()) {

            appendRelationship(body, property, fieldName);
        } else {

            final @Nullable AnnotationSpec masked = findMasked(property);

            if (masked != null) {

                appendMaskedCall(body, fieldName, masked);
            } else {

                body.add(scalarPattern(property.type()), fieldName, fieldName);
            }
        }
    }

    private static String scalarPattern(final TypeName type) {

        if (isMapType(type)) {

            return MAP_PATTERN;
        }

        if (isCollectionType(type)) {

            return COLLECTION_PATTERN;
        }
        return FIELD_PATTERN;
    }

    private static void appendRelationship(
        final CodeBlock.Builder body, final PropertyDescriptor property, final String fieldName) {

        if (property.relationship() != null && property.relationship().isCollection()) {

            body.add(COLLECTION_PATTERN, fieldName, fieldName);
        } else {

            body.add(".relationshipField($S, $L, related -> related.getId())\n", fieldName, fieldName);
        }
    }

    private static
        void appendMaskedCall(final CodeBlock.Builder body, final String fieldName, final AnnotationSpec masked) {

        final @Nullable String customFqn = readClassMember(masked, CUSTOM_MEMBER);

        if (customFqn != null && !NONE_SENTINEL_FQN.equals(customFqn)) {

            body.add(".maskedField($S, $L, new $T())\n", fieldName, fieldName, ClassName.bestGuess(customFqn));
            return;
        }

        final String strategyName = readEnumMember(masked, STRATEGY_MEMBER, DEFAULT_STRATEGY);
        body.add(".maskedField($S, $L, $T.$L)\n", fieldName, fieldName, ProcessorClassNames.MASK_STRATEGY,
            strategyName);
    }

    /**
     * Resolves the masking directive for a property's annotations,
     * or {@code null} if the property carries no {@code @Masked}.
     * Exposed so text-rendering generators (DTO records) can emit
     * the same {@code SafeToStringWriter} chain this builder emits
     * for class types.
     *
     * @param  annotations the property's propagated annotations
     * @return             the masking directive, or {@code null}
     *                     when {@code @Masked} is absent
     */
    public static @Nullable MaskingDirective resolveMasking(final List<AnnotationSpec> annotations) {

        for (final AnnotationSpec annotation: annotations) {

            if (AnnotationSpecs.hasSimpleName(annotation, ProcessorClassNames.MASKED)) {

                final @Nullable String customFqn = readClassMember(annotation, CUSTOM_MEMBER);

                if (customFqn != null && !NONE_SENTINEL_FQN.equals(customFqn)) {

                    return new MaskingDirective(null, customFqn);
                }
                return new MaskingDirective(readEnumMember(annotation, STRATEGY_MEMBER, DEFAULT_STRATEGY), null);
            }
        }
        return null;
    }

    private static @Nullable AnnotationSpec findMasked(final PropertyDescriptor property) {

        for (final AnnotationSpec annotation: property.annotations()) {

            if (AnnotationSpecs.hasSimpleName(annotation, ProcessorClassNames.MASKED)) {

                return annotation;
            }
        }
        return null;
    }

    private static
        String readEnumMember(final AnnotationSpec annotation, final String memberName, final String fallback) {

        final List<CodeBlock> values = annotation.members.get(memberName);

        if (values == null || values.isEmpty()) {

            return fallback;
        }
        final String text = values.get(0).toString();
        final int dot = text.lastIndexOf('.');

        if (dot < 0) {

            return text;
        }
        return text.substring(dot + 1);
    }

    private static @Nullable String readClassMember(final AnnotationSpec annotation, final String memberName) {

        final List<CodeBlock> values = annotation.members.get(memberName);

        if (values == null || values.isEmpty()) {

            return null;
        }
        final String text = values.get(0).toString();

        if (text.endsWith(CLASS_LITERAL_SUFFIX)) {

            return text.substring(0, text.length() - CLASS_LITERAL_SUFFIX.length());
        }
        return text;
    }

    private static boolean isMapType(final TypeName type) {

        return matchesRawFqn(type, MAP_FQN);
    }

    private static boolean isCollectionType(final TypeName type) {

        for (final String fqn: COLLECTION_FQNS) {

            if (matchesRawFqn(type, fqn)) {

                return true;
            }
        }
        return false;
    }

    private static boolean matchesRawFqn(final TypeName type, final String fqn) {

        if (type instanceof final ParameterizedTypeName parameterized) {

            return parameterized.rawType.canonicalName().equals(fqn);
        }
        return type instanceof final ClassName className && className.canonicalName().equals(fqn);
    }

    /**
     * Resolved masking instruction for one property: either a
     * built-in {@code MaskStrategy} constant name, or the fully
     * qualified name of a user-supplied {@code MaskFunction}.
     * Exactly one of the two is non-{@code null}.
     *
     * @param  strategyName the {@code MaskStrategy} constant name
     *                      (e.g. {@code LAST_FOUR}), or {@code null}
     *                      when a custom function is used
     * @param  customFqn    the fully qualified custom-function class
     *                      name, or {@code null} when a built-in
     *                      strategy is used
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record MaskingDirective(@Nullable String strategyName, @Nullable String customFqn) {}
}
