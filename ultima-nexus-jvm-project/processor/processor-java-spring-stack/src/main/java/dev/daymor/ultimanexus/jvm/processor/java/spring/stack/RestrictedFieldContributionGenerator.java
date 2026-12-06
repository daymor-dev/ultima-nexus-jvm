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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedFieldConfig;

/**
 * Generates a {@code @Component}-annotated
 * {@code RestrictedFieldRegistryContribution} bean for an entity
 * whose resolved {@code SecurityConfig} carries any
 * {@code @RestrictedField} components.
 *
 * <p>
 * The generated bean contributes its DTOs' per-field configuration
 * to the framework's {@code RestrictedFieldRegistry} at startup; the
 * Jackson read- and write-side modifiers consult the registry on
 * every serialisation / deserialisation to apply masking and write
 * guards.
 * </p>
 *
 * <p>
 * The bean is emitted once per entity, keyed on every DTO class
 * (response, request, patch-request, plus the SINGLE-mode unified
 * DTO when applicable) so the registry can locate the per-field
 * configuration regardless of which DTO surface Jackson is
 * processing.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RestrictedFieldContributionGenerator {

    /** Generated class name suffix. */
    private static final String SUFFIX = "RestrictedFieldContribution";

    /** {@code java.util} package shared by {@link #SET} and {@link #MAP}. */
    private static final String JAVA_UTIL = "java.util";

    /** {@code java.lang} package shared by the boxed type references. */
    private static final String JAVA_LANG = "java.lang";

    /** JavaPoet template fragment for opening {@code Map.ofEntries(}. */
    private static final String MAP_OF_ENTRIES = "$T.ofEntries(";

    /** Security-contract package shared by {@link #CONTRIBUTION} and {@link #RUNTIME_CONFIG}. */
    private static final String SECURITY_CONTRACT_PKG = "dev.daymor.ultimanexus.jvm.application.contract.security";

    /** Spring's {@code @Component} stereotype. */
    private static final ClassName COMPONENT = ClassName.get("org.springframework.stereotype", "Component");

    /** Runtime SPI marker. */
    private static final ClassName CONTRIBUTION
        = ClassName.get(SECURITY_CONTRACT_PKG, "RestrictedFieldRegistryContribution");

    /** Runtime per-field config record. */
    private static final ClassName RUNTIME_CONFIG
        = ClassName.get(SECURITY_CONTRACT_PKG, "RuntimeRestrictedFieldConfig");

    /** Built-in {@code MaskStrategy} enum referenced by emission. */
    private static final ClassName MASK_STRATEGY
        = ClassName.get("dev.daymor.ultimanexus.jvm.annotation", "MaskStrategy");

    /** {@code Set} type used in the emitted role-set literal. */
    private static final ClassName SET = ClassName.get(JAVA_UTIL, "Set");

    /** {@code Map} type used in the emitted contribution. */
    private static final ClassName MAP = ClassName.get(JAVA_UTIL, "Map");

    /** {@code Class<?>} parameter shape for the contribution-map keys. */
    private static final ParameterizedTypeName CLASS_WILDCARD
        = ParameterizedTypeName.get(ClassName.get(JAVA_LANG, "Class"), WildcardTypeName.subtypeOf(Object.class));

    /** {@code Map<String, RuntimeRestrictedFieldConfig>} — per-field map. */
    private static final ParameterizedTypeName PER_FIELD_MAP
        = ParameterizedTypeName.get(MAP, ClassName.get(JAVA_LANG, "String"), RUNTIME_CONFIG);

    /** {@code Map<Class<?>, Map<String, RuntimeRestrictedFieldConfig>>} — return type. */
    private static final ParameterizedTypeName CONTRIBUTION_MAP
        = ParameterizedTypeName.get(MAP, CLASS_WILDCARD, PER_FIELD_MAP);

    private RestrictedFieldContributionGenerator() {

        // Not instantiable
    }

    /**
     * Builds the contribution {@link JavaFile} for the entity.
     *
     * @param  packageName      the package the generated bean lives in.
     * @param  entitySimpleName the entity's simple name (used in the
     *                          generated class name).
     * @param  dtoTypes         every DTO class name the entity emits
     *                          that should advertise the same per-
     *                          field map (response, request,
     *                          patch-request, or the SINGLE-mode
     *                          unified DTO).
     * @param  restrictedFields the per-component restricted-field
     *                          configuration resolved from the
     *                          {@code @Secured} entity.
     * @param  processorName    the fully qualified name of the
     *                          invoking processor, embedded in
     *                          {@code @Generated}.
     * @return                  the generated {@link JavaFile}.
     */
    static JavaFile generate(
        final String packageName, final String entitySimpleName, final List<ClassName> dtoTypes,
        final Map<String, RestrictedFieldConfig> restrictedFields, final String processorName) {

        final String className = entitySimpleName + SUFFIX;
        final FieldSpec mapField
            = FieldSpec.builder(CONTRIBUTION_MAP, "contributions", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .initializer(buildContributionMap(dtoTypes, restrictedFields))
                .build();
        final MethodSpec contribute = MethodSpec.methodBuilder("contribute")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(CONTRIBUTION_MAP)
            .addStatement("return contributions")
            .build();
        final TypeSpec type = TypeSpec.classBuilder(className)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(COMPONENT)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build())
            .addSuperinterface(CONTRIBUTION)
            .addField(mapField)
            .addMethod(contribute)
            .build();
        return JavaFile.builder(packageName, type).skipJavaLangImports(true).build();
    }

    private static CodeBlock buildContributionMap(
        final List<ClassName> dtoTypes, final Map<String, RestrictedFieldConfig> restrictedFields) {

        final CodeBlock fieldMap = buildFieldMap(restrictedFields);
        final CodeBlock.Builder mapBuilder = CodeBlock.builder().add(MAP_OF_ENTRIES, MAP);

        for (int i = 0; i < dtoTypes.size(); i++) {

            if (i > 0) {

                mapBuilder.add(", ");
            }
            mapBuilder.add("$T.entry($T.class, $L)", MAP, dtoTypes.get(i), fieldMap);
        }
        mapBuilder.add(")");
        return mapBuilder.build();
    }

    private static CodeBlock buildFieldMap(final Map<String, RestrictedFieldConfig> restrictedFields) {

        final Map<String, RestrictedFieldConfig> ordered = new LinkedHashMap<>(restrictedFields);

        if (ordered.isEmpty()) {

            return CodeBlock.of("$T.of()", MAP);
        }
        final CodeBlock.Builder builder = CodeBlock.builder().add(MAP_OF_ENTRIES, MAP);
        boolean first = true;

        for (final Map.Entry<String, RestrictedFieldConfig> entry: ordered.entrySet()) {

            if (!first) {

                builder.add(", ");
            }
            builder.add("$T.entry($S, $L)", MAP, entry.getKey(), buildConfig(entry.getValue()));
            first = false;
        }
        builder.add(")");
        return builder.build();
    }

    private static CodeBlock buildConfig(final RestrictedFieldConfig config) {

        return CodeBlock.of("new $T($T.of($L), $L, $L, $T.$L)", RUNTIME_CONFIG, SET, quotedRoles(config.roles()),
            config.onRead(), config.onWrite(), MASK_STRATEGY, config.mask().name());
    }

    private static CodeBlock quotedRoles(final List<String> roles) {

        final CodeBlock.Builder builder = CodeBlock.builder();
        boolean first = true;

        for (final String role: roles) {

            if (!first) {

                builder.add(", ");
            }
            builder.add("$S", role);
            first = false;
        }
        return builder.build();
    }
}
