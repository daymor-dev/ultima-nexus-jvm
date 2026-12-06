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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ToStringMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ToStringMethodBuilder.MaskingDirective;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Generates a DTO {@code record} for one
 * {@link DtoTarget} of a user-annotated source type.
 *
 * <p>
 * The generated record carries one component per property that
 * {@link DtoMembership#includesIn(String, DtoTarget)} reports as
 * included in the requested target. Source declaration order is
 * preserved because {@link DtoMembership} preserves source order
 * on its field-name keys. The user's annotations on each property
 * (Jakarta validation, {@code @Nullable}, etc.) propagate
 * unchanged onto the record component so the wire payload
 * carries the same constraints as the source.
 * </p>
 *
 * <p>
 * The record itself is marked with
 * {@link javax.annotation.processing.Generated} so static-analysis
 * tools can identify the artifact, and is emitted into the
 * caller-supplied package — typically
 * {@code <source-package>.<DtoNamingConfig.Packages.dto()>}.
 * </p>
 *
 * <p>
 * Records are emitted by hand-rendered source rather than via
 * JavaPoet because the framework's JavaPoet 1.13 release has no
 * native record-type support — the same approach the framework
 * uses for the typed {@code FilterRequest} records.
 * </p>
 *
 * <p>
 * To-one relationship components ({@code @ManyToOne} /
 * {@code @OneToOne}) mirror the source property type as-is — a
 * single reference that serializes safely. Collection-valued
 * relationships ({@code @OneToMany} / {@code @ManyToMany}) never
 * become components: membership resolution excludes them so the
 * to-many association is reached through its sub-resource, HATEOAS
 * link, and {@code ?expand=} projection rather than inlined into
 * the owning record's body.
 * </p>
 *
 * {@snippet :
 *
 * DtoMembership membership = DtoMembershipResolver.resolve(properties, "id", Set.of(), Map.of(), dtoConfig,
 *     DtoMembershipResolver.IdAllocation.SERVER_ALLOCATED,
 *     new DtoMembershipResolver.Reporting(sourceElement, messager));
 *
 * DtoRecordGenerator generator = new DtoRecordGenerator("com.example.dto", "CompanyDto", properties, membership,
 *     DtoTarget.SINGLE, "com.example.processor.Proc");
 *
 * String source = generator.renderSource();
 *
 * generator.write(environment, origin);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// Cohesive hand-rendered source emitter: the many small render* helpers and the
// step-by-step StringBuilder appends are the nature of a text code generator, not a design smell.
@SuppressWarnings({
    "PMD.GodClass", "PMD.TooManyMethods", "PMD.ConsecutiveLiteralAppends"
})
public final class DtoRecordGenerator {

    /** Fully qualified name of {@code javax.annotation.processing.Generated}. */
    private static final String GENERATED_FQN = "javax.annotation.processing.Generated";

    /** Java-language package, skipped from generated imports. */
    private static final String JAVA_LANG_PACKAGE = "java.lang";

    /** Source-field name of the always-prepended identifier component. */
    private static final String ID_FIELD = "id";

    /** Closing-quote-then-newline fragment used by the source emitter. */
    private static final String QUOTE_NEWLINE = "\")\n";

    /** {@code SafeToStringWriter.maskedField} method name. */
    private static final String MASKED_FIELD_METHOD = "maskedField";

    /** The package the generated record will live in. */
    private final String packageName;

    /** The simple name of the generated record (e.g. {@code CompanyDto}). */
    private final String generatedSimpleName;

    /** Properties of the source type, in source declaration order. */
    private final List<PropertyDescriptor> properties;

    /** Resolved per-field membership. */
    private final DtoMembership membership;

    /** The DTO target this record is generated for. */
    private final DtoTarget target;

    /** The fully qualified name of the processor that generated this record. */
    private final String processorClassName;

    /** Type-level annotations to emit immediately before the {@code public record} declaration. */
    private final List<AnnotationSpec> typeLevelAnnotations;

    /**
     * Creates a new generator.
     *
     * @param packageName          the package the generated record
     *                             will live in
     * @param generatedSimpleName  the simple name of the generated
     *                             record (e.g. {@code CompanyDto})
     * @param properties           the properties of the source type,
     *                             in source declaration order
     * @param membership           the resolved per-field membership
     * @param target               the DTO target this record is
     *                             generated for
     * @param processorClassName   the fully qualified name of the
     *                             processor that produced this
     *                             record, embedded in
     *                             {@code @Generated}
     * @param typeLevelAnnotations annotations to emit above the
     *                             {@code public record} declaration
     *                             (in addition to {@code @Generated});
     *                             pass {@link List#of()} when the
     *                             source type carries none worth
     *                             propagating
     */
    public DtoRecordGenerator(
        final String packageName, final String generatedSimpleName, final List<PropertyDescriptor> properties,
        final DtoMembership membership, final DtoTarget target, final String processorClassName,
        final List<AnnotationSpec> typeLevelAnnotations) {

        this.packageName = packageName;
        this.generatedSimpleName = generatedSimpleName;
        this.properties = List.copyOf(properties);
        this.membership = membership;
        this.target = target;
        this.processorClassName = processorClassName;
        this.typeLevelAnnotations = List.copyOf(typeLevelAnnotations);
    }

    /**
     * Renders the DTO record source as a string, without writing it.
     * Exposed so unit tests can assert on the emitted content
     * without needing a {@link SourceEnvironment}.
     *
     * @return the generated record source
     */
    public String renderSource() {

        final List<PropertyDescriptor> included = retainedProperties();
        final Set<String> imports = collectImports(included);
        final StringBuilder out = new StringBuilder(1_024);
        renderHeader(out, imports);
        renderRecordSignature(out, included);
        return out.toString();
    }

    /**
     * Writes the generated DTO record through the given environment.
     *
     * @param environment the environment the record is written through
     * @param origin      the declaration the record was generated from
     */
    public void write(final SourceEnvironment environment, final SourceElement origin) {

        environment.output().writeSource(qualifiedName(), renderSource(), origin);
    }

    /**
     * Returns the {@link ClassName} of the generated record.
     *
     * @return the fully qualified {@link ClassName}
     */
    public ClassName generatedClassName() {

        return ClassName.get(packageName, generatedSimpleName);
    }

    private String qualifiedName() {

        return packageName + '.' + generatedSimpleName;
    }

    private List<PropertyDescriptor> retainedProperties() {

        return properties.stream().filter(property -> membership.includesIn(property.fieldName(), target)).toList();
    }

    private Set<String> collectImports(final List<PropertyDescriptor> included) {

        final Set<String> imports = new LinkedHashSet<>();
        imports.add(GENERATED_FQN);

        if (emitsIdentifiable(included)) {

            imports.add(DtoClassNames.IDENTIFIABLE.canonicalName());

            if (emitsCompiledJson()) {

                imports.add(DtoClassNames.JSON_ATTRIBUTE.canonicalName());
            }
        }

        for (final AnnotationSpec annotation: typeLevelAnnotations) {

            collectTypeImports(annotation.type, imports);
            AnnotationFqnShortener.collectImports(annotation, imports);
        }

        for (final PropertyDescriptor property: included) {

            collectTypeImports(property.type(), imports);

            for (final AnnotationSpec annotation: property.annotations()) {

                collectTypeImports(annotation.type, imports);
                AnnotationFqnShortener.collectImports(annotation, imports);
            }
        }
        collectToStringImports(included, imports);
        return imports;
    }

    private static void collectToStringImports(final List<PropertyDescriptor> included, final Set<String> imports) {

        if (included.isEmpty()) {

            return;
        }
        imports.add(ProcessorClassNames.SAFE_TO_STRING_WRITER.canonicalName());

        for (final PropertyDescriptor property: included) {

            final MaskingDirective directive = ToStringMethodBuilder.resolveMasking(property.annotations());

            if (directive == null) {

                continue;
            }

            if (directive.strategyName() != null) {

                imports.add(ProcessorClassNames.MASK_STRATEGY.canonicalName());
            } else if (directive.customFqn() != null) {

                imports.add(directive.customFqn());
            }
        }
    }

    private boolean emitsIdentifiable(final List<PropertyDescriptor> included) {

        if (target != DtoTarget.RESPONSE && target != DtoTarget.SINGLE) {

            return false;
        }
        return !included.isEmpty() && ID_FIELD.equals(included.get(0).fieldName());
    }

    private static void collectTypeImports(final TypeName type, final Set<String> sink) {

        if (type instanceof final ClassName className) {

            final String pkg = className.packageName();

            if (!pkg.isEmpty() && !JAVA_LANG_PACKAGE.equals(pkg)) {

                sink.add(pkg + '.' + className.simpleName());
            }
            return;
        }

        if (type instanceof final ParameterizedTypeName parameterized) {

            collectTypeImports(parameterized.rawType, sink);

            for (final TypeName argument: parameterized.typeArguments) {

                collectTypeImports(argument, sink);
            }
        }
    }

    private void renderHeader(final StringBuilder out, final Set<String> imports) {

        out.append("package ").append(packageName).append(";\n\n");

        for (final String fqn: imports) {

            out.append("import ").append(fqn).append(";\n");
        }
        out.append('\n');
    }

    private void renderRecordSignature(final StringBuilder out, final List<PropertyDescriptor> included) {

        final boolean emitIdentifiable = emitsIdentifiable(included);
        out.append("@Generated(\"").append(processorClassName).append(QUOTE_NEWLINE);

        for (final AnnotationSpec annotation: typeLevelAnnotations) {

            renderAnnotation(out, annotation);
            out.append('\n');
        }
        out.append("public record ").append(generatedSimpleName);

        if (included.isEmpty()) {

            out.append("() {}\n");
            return;
        }
        out.append("(\n");

        for (int idx = 0; idx < included.size(); idx++) {

            final PropertyDescriptor property = included.get(idx);
            renderComponent(out, property);

            if (idx < included.size() - 1) {

                out.append(',');
            }
            out.append('\n');
        }
        out.append(')');

        if (emitIdentifiable) {

            out.append(" implements Identifiable<").append(renderTypeName(included.get(0).type())).append("> {\n");
            renderIdentifiableMethods(out, included.get(0).type(), emitsCompiledJson());
            renderToStringMethod(out, included);
            out.append("}\n");
        } else {

            out.append(" {\n");
            renderToStringMethod(out, included);
            out.append("}\n");
        }
    }

    private boolean emitsCompiledJson() {

        return typeLevelAnnotations.stream()
            .anyMatch(annotation -> DtoClassNames.COMPILED_JSON.equals(annotation.type));
    }

    private static
        void renderIdentifiableMethods(final StringBuilder out, final TypeName idType, final boolean compiledJson) {

        final String idTypeName = renderTypeName(idType);

        if (compiledJson) {

            // The record already exposes `id` as a component, so DSL-JSON sees this accessor as a
            // second binding for the same property and refuses the type with "Duplicate alias
            // detected on property: id". The accessor exists for Identifiable, not for JSON, so it
            // is excluded from the converter rather than the interface being dropped.
            out.append("\n    @JsonAttribute(ignore = true)");
        }
        out.append("\n    @Override\n    public ")
            .append(idTypeName)
            .append(" getId() {\n\n        return id;\n    }\n\n    @Override\n"
                + "    public int compareTo(final Identifiable<")
            .append(idTypeName)
            .append("> other) {\n\n        if (id == null || other.getId() == null) {\n\n            return 0;\n"
                + "        }\n        return id.compareTo(other.getId());\n    }\n");
    }

    private void renderToStringMethod(final StringBuilder out, final List<PropertyDescriptor> included) {

        out.append("\n    @Override\n    public String toString() {\n\n")
            .append("        return SafeToStringWriter.of(\"")
            .append(generatedSimpleName)
            .append(QUOTE_NEWLINE);

        for (final PropertyDescriptor property: included) {

            renderToStringField(out, property);
        }
        out.append("            .build();\n    }\n");
    }

    private static void renderToStringField(final StringBuilder out, final PropertyDescriptor property) {

        final String fieldName = property.fieldName();
        final MaskingDirective directive = ToStringMethodBuilder.resolveMasking(property.annotations());

        if (directive != null) {

            renderMaskedField(out, fieldName, directive);
        } else if (isMapType(property.type())) {

            appendWriterCall(out, "mapField", fieldName, "");
        } else if (isCollectionType(property.type())) {

            appendWriterCall(out, "collectionField", fieldName, "");
        } else {

            appendWriterCall(out, "field", fieldName, "");
        }
    }

    private static
        void renderMaskedField(final StringBuilder out, final String fieldName, final MaskingDirective directive) {

        if (directive.customFqn() != null) {

            final String simple = directive.customFqn().substring(directive.customFqn().lastIndexOf('.') + 1);
            appendWriterCall(out, MASKED_FIELD_METHOD, fieldName, ", new " + simple + "()");
        } else {

            appendWriterCall(out, MASKED_FIELD_METHOD, fieldName, ", MaskStrategy." + directive.strategyName());
        }
    }

    private static void appendWriterCall(
        final StringBuilder out, final String method, final String fieldName, final String extraArgs) {

        out.append("            .")
            .append(method)
            .append("(\"")
            .append(fieldName)
            .append("\", ")
            .append(fieldName)
            .append(extraArgs)
            .append(")\n");
    }

    private static boolean isMapType(final TypeName type) {

        return "java.util.Map".equals(rawCanonicalName(type));
    }

    private static boolean isCollectionType(final TypeName type) {

        final String raw = rawCanonicalName(type);
        return "java.util.Collection".equals(raw) || "java.util.List".equals(raw) || "java.util.Set".equals(raw);
    }

    private static String rawCanonicalName(final TypeName type) {

        if (type instanceof final ParameterizedTypeName parameterized) {

            return parameterized.rawType.canonicalName();
        }

        if (type instanceof final ClassName className) {

            return className.canonicalName();
        }
        return "";
    }

    private static void renderComponent(final StringBuilder out, final PropertyDescriptor property) {

        final String indent = "        ";

        for (final AnnotationSpec annotation: property.annotations()) {

            out.append(indent);
            renderAnnotation(out, annotation);
            out.append('\n');
        }
        out.append(indent).append(renderTypeName(property.type())).append(' ').append(property.fieldName());
    }

    private static void renderAnnotation(final StringBuilder out, final AnnotationSpec annotation) {

        out.append('@').append(renderTypeName(annotation.type));

        if (annotation.members.isEmpty()) {

            return;
        }
        out.append('(');
        boolean first = true;

        for (final Map.Entry<String, List<CodeBlock>> entry: annotation.members.entrySet()) {

            for (final CodeBlock value: entry.getValue()) {

                if (!first) {

                    out.append(", ");
                }
                out.append(entry.getKey()).append(" = ").append(AnnotationFqnShortener.shortenFqns(value.toString()));
                first = false;
            }
        }
        out.append(')');
    }

    private static String renderTypeName(final TypeName type) {

        if (type instanceof final ClassName className) {

            return className.simpleName();
        }

        if (type instanceof final ParameterizedTypeName parameterized) {

            final StringBuilder out = new StringBuilder(64);
            out.append(parameterized.rawType.simpleName()).append('<');

            for (int idx = 0; idx < parameterized.typeArguments.size(); idx++) {

                out.append(renderTypeName(parameterized.typeArguments.get(idx)));

                if (idx < parameterized.typeArguments.size() - 1) {

                    out.append(", ");
                }
            }
            out.append('>');
            return out.toString();
        }
        return type.toString();
    }
}
