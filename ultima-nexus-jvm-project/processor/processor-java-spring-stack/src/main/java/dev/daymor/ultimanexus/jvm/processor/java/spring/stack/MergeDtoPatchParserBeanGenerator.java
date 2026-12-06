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

import java.util.Objects;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates a Spring {@code @Configuration} class that exposes a
 * typed {@code dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.MergeDtoPatchParser}
 * {@code @Bean} for an entity, autowired from a
 * {@code dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer}
 * already on the context.
 *
 * <p>
 * The bean is required by the multi-strategy controller surface
 * (see
 * {@code MvcControllerPatchByIdMultiStrategy.getMergeDtoPatchParser()})
 * which routes {@code application/json} bodies through the typed
 * partial-DTO parser. Single-strategy controllers (those that only
 * accept the bare {@code application/json} merge-DTO format) do
 * not need this bean — they consume the entity body directly via
 * Spring's {@code HttpMessageConverter} chain.
 * </p>
 *
 * <p>
 * The {@code @Bean} method takes a
 * {@code dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer}
 * as a constructor parameter; if no body-deserializer adapter
 * (Jackson, DSL-JSON, ...) is on the classpath the application
 * fails fast at startup with a clear missing-bean diagnostic.
 * </p>
 *
 * <p>
 * The parser's partial-DTO type is the entity's dedicated
 * {@code {Entity}PatchRequest} record when the entity declares a
 * split-DTO topology, or the generated entity itself when the wire
 * and domain shapes coincide. The {@code partialType()} resolution
 * below isolates that choice in one place.
 * </p>
 *
 * {@snippet :
 *
 * MergeDtoPatchParserBeanGenerator gen = new MergeDtoPatchParserBeanGenerator(metadata, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    PatchApplierGenerator
 * @since  0.9.0
 */
public final class MergeDtoPatchParserBeanGenerator {

    /** Suffix appended to the entity simple-name to form the configuration class. */
    private static final String SUFFIX = "MergeDtoPatchParserConfig";

    /**
     * Suffix appended to the decapitalised entity simple-name to
     * form the {@code @Bean} method name (e.g. {@code companyMergeDtoPatchParser}).
     *
     * <p>
     * Spring derives the bean name from the {@code @Bean} method
     * name by default, so this suffix is also the qualifier value
     * the multi-strategy controller emits via
     * {@code @Qualifier("...")} to disambiguate among the per-entity
     * parser beans on the context. The matching constant lives in
     * {@code MultiStrategyPatchControllerSupport.MERGE_DTO_PARSER_BEAN_SUFFIX};
     * the two MUST stay in sync — a typo on either side silently
     * re-introduces the multi-bean ambiguity.
     * </p>
     */
    private static final String BEAN_METHOD_SUFFIX = "MergeDtoPatchParser";

    /** Constructor parameter name for the body deserializer dependency. */
    private static final String DESERIALIZER_PARAM = "bodyDeserializer";

    /** {@code @Generated.value} attribute name. */
    private static final String GENERATED_VALUE_ATTR = "value";

    /** The entity metadata driving the generation. */
    private final EntityMetadata metadata;

    /** The canonical name of the invoking processor for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new bean-generator for the given entity.
     *
     * @param metadata      the entity metadata.
     * @param processorName the canonical processor name forwarded
     *                      to the {@code @Generated} annotation.
     */
    public MergeDtoPatchParserBeanGenerator(final EntityMetadata metadata, final String processorName) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.processorName = Objects.requireNonNull(processorName, "processorName");
    }

    /**
     * Generates the configuration class as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName entityType = partialType();
        final ClassName configType = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SUFFIX);
        final ParameterizedTypeName parserType
            = ParameterizedTypeName.get(SpringClassNames.MERGE_DTO_PATCH_PARSER, entityType);
        final String beanName = NamingConventions.decapitalize(metadata.entitySimpleName()) + BEAN_METHOD_SUFFIX;

        final MethodSpec beanMethod = MethodSpec.methodBuilder(beanName)
            .addAnnotation(SpringClassNames.BEAN)
            .addModifiers(Modifier.PUBLIC)
            .returns(parserType)
            .addParameter(ParameterSpec.builder(SpringClassNames.BODY_DESERIALIZER, DESERIALIZER_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("return new $T<>($N, $T.class)", SpringClassNames.MERGE_DTO_PATCH_PARSER, DESERIALIZER_PARAM,
                entityType)
            .build();

        final TypeSpec type = TypeSpec.classBuilder(configType)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.CONFIGURATION)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(GENERATED_VALUE_ATTR, "$S", processorName)
                .build())
            .addMethod(beanMethod)
            .build();

        return JavaFile.builder(metadata.packageName(), type).indent("    ").skipJavaLangImports(true).build();
    }

    /**
     * Resolves the partial-DTO {@link ClassName} for the entity.
     *
     * <p>
     * When the entity declares a dedicated patch-request body type
     * (a {@code {Entity}PatchRequest} record under the split-DTO
     * topology) the parser deserialises into that record; otherwise
     * the request body type for the entity's topology is used. In
     * the collapsed (NONE) topology that resolves to the generated
     * entity; in SINGLE topology it resolves to the unified
     * {@code {Entity}Dto} the entire surface speaks. The
     * {@code PatchApplier} expects this same type — the two must
     * stay aligned.
     * </p>
     *
     * @return the partial-DTO type.
     */
    private ClassName partialType() {

        final ClassName patchRequest = metadata.bodyTypes().patchRequest();

        if (patchRequest != null) {

            return patchRequest;
        }
        return metadata.bodyTypes().request();
    }
}
