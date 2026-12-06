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

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

/**
 * Generates a per-entity
 * {@code <Entity>OnTheFlyFilterSpecBuilderConfig} Spring
 * {@code @Configuration} class exposing one {@code @Bean}
 * method that returns an
 * {@code OnTheFlyFilterSpecBuilder<<Entity>Entity>} composing the
 * runtime {@code FilterSpecificationBuilder} with the entity's
 * generated {@code <Entity>InverseRegistry.INSTANCE}.
 *
 * <p>
 * The bean is consumed by the generated {@code <Entity>Controller}
 * when the entity carries
 * {@code @Queryable(filterable = true)}: the on-the-fly
 * {@code ?fields=} filtered handler injects this builder, calls
 * {@code build(filter, query.order())} to translate the typed
 * {@code FilterRequest} into a JPA {@code Specification}, and
 * passes the spec to the {@code OnTheFlyProjectionResolver}.
 * </p>
 *
 * <p>
 * Generating this as a per-entity bean keeps the MVC layer free of
 * a {@code spring-data-filter} dependency — the SAM seam
 * ({@code OnTheFlyFilterSpecBuilder}) lives in
 * {@code spring-web-mvc-projection}, the implementation lives in
 * the entity's generated package alongside the rest of its CRUD
 * stack, and one {@code FilterSpecificationBuilder} is shared
 * across requests (the builder is stateless).
 * </p>
 *
 * {@snippet :
 *
 * EntityOnTheFlyFilterSpecBuilderBeanGenerator gen
 *     = new EntityOnTheFlyFilterSpecBuilderBeanGenerator(metadata, config, "proc.Name");
 *
 * JavaFile file = gen.generate();
 *
 * // Produces:
 * // @Configuration
 * // public class CompanyOnTheFlyFilterSpecBuilderConfig {
 * //
 * //     @Bean
 * //     public OnTheFlyFilterSpecBuilder<CompanyEntity> companyOnTheFlyFilterSpecBuilder() {
 * //
 * //         final FilterSpecificationBuilder<CompanyEntity> builder
 * //             = new FilterSpecificationBuilder<>(CompanyInverseRegistry.INSTANCE);
 * //         return (filter, order) -> builder.build(filter, null, order);
 * //     }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityInverseRegistryGenerator
 * @since  0.9.0
 */
@SuppressWarnings("PMD.LongVariable")
public final class EntityOnTheFlyFilterSpecBuilderBeanGenerator {

    /** FQN of Spring's {@code org.springframework.context.annotation} package. */
    private static final String SPRING_CONTEXT_ANNOTATION_PACKAGE = "org.springframework.context.annotation";

    /** FQN of the {@code spring-web-mvc-projection} package. */
    private static final String SPRING_WEB_MVC_PROJECTION_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection";

    /** FQN of the {@code spring-data-filter} package. */
    private static final String SPRING_DATA_FILTER_PACKAGE
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter";

    /** Simple name of the runtime SAM the generated bean returns. */
    private static final String SAM_SIMPLE_NAME = "OnTheFlyFilterSpecBuilder";

    /** FQN of the runtime SAM the generated bean returns. */
    private static final ClassName ON_THE_FLY_FILTER_SPEC_BUILDER
        = ClassName.get(SPRING_WEB_MVC_PROJECTION_PACKAGE, SAM_SIMPLE_NAME);

    /** FQN of the runtime {@code FilterSpecificationBuilder} the generated bean composes. */
    private static final ClassName FILTER_SPECIFICATION_BUILDER
        = ClassName.get(SPRING_DATA_FILTER_PACKAGE, "FilterSpecificationBuilder");

    /** FQN of Spring's {@code @Configuration} annotation. */
    private static final ClassName SPRING_CONFIGURATION
        = ClassName.get(SPRING_CONTEXT_ANNOTATION_PACKAGE, "Configuration");

    /** FQN of Spring's {@code @Bean} annotation. */
    private static final ClassName SPRING_BEAN = ClassName.get(SPRING_CONTEXT_ANNOTATION_PACKAGE, "Bean");

    /** Suffix appended to a source POJO's simple name to derive its generated entity class. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** Suffix appended to a source POJO's simple name to derive the holder-bean configuration class. */
    private static final String CONFIG_SUFFIX = "OnTheFlyFilterSpecBuilderConfig";

    /** Suffix appended to a source POJO's simple name to derive the bean method name. */
    private static final String BEAN_METHOD_SUFFIX = SAM_SIMPLE_NAME;

    /** Suffix appended to a source POJO's simple name to derive the inverse-registry class. */
    private static final String INVERSE_REGISTRY_SUFFIX = "InverseRegistry";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Local variable name for the {@code FilterSpecificationBuilder} held by the bean method. */
    private static final String BUILDER_VAR = "builder";

    /** Entity metadata the generator reads the source package + simple name from. */
    private final EntityMetadata metadata;

    /** Query configuration (must be enabled — same gate as the on-the-fly weave). */
    private final QueryConfig config;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new spec-builder bean generator.
     *
     * @param entityMetadata the entity metadata supplying the
     *                       package + simple name.
     * @param queryConfig    the query configuration; must be
     *                       {@linkplain QueryConfig#enabled() enabled}.
     * @param processorName  the canonical processor name written
     *                       to {@code @Generated}.
     */
    public EntityOnTheFlyFilterSpecBuilderBeanGenerator(
        final EntityMetadata entityMetadata, final QueryConfig queryConfig, final String processorName) {

        this.metadata = entityMetadata;
        this.config = queryConfig;
        this.processorName = processorName;
    }

    /**
     * Generates the spec-builder bean configuration class as a
     * {@link JavaFile}.
     *
     * @return                       the generated Java file.
     * @throws IllegalStateException if {@link QueryConfig#enabled()}
     *                               is {@code false}.
     */
    public JavaFile generate() {

        if (!config.enabled()) {

            throw new IllegalStateException(
                "QueryConfig must be enabled to generate the on-the-fly filter spec-builder bean");
        }
        final String sourceSimpleName = metadata.entitySimpleName();
        final String packageName = metadata.packageName();
        final ClassName entityClass = ClassName.get(packageName, sourceSimpleName + ENTITY_SUFFIX);
        final ClassName inverseRegistryClass = ClassName.get(packageName, sourceSimpleName + INVERSE_REGISTRY_SUFFIX);
        final ParameterizedTypeName samType = ParameterizedTypeName.get(ON_THE_FLY_FILTER_SPEC_BUILDER, entityClass);
        final ParameterizedTypeName builderType = ParameterizedTypeName.get(FILTER_SPECIFICATION_BUILDER, entityClass);

        final MethodSpec beanMethod = MethodSpec.methodBuilder(beanMethodName(sourceSimpleName))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SPRING_BEAN)
            .returns(samType)
            .addStatement("final $T $N = new $T<>($T.INSTANCE)", builderType, BUILDER_VAR, FILTER_SPECIFICATION_BUILDER,
                inverseRegistryClass)
            .addStatement("return (filter, order) -> $N.build(filter, null, order)", BUILDER_VAR)
            .build();

        final TypeSpec type = TypeSpec.classBuilder(sourceSimpleName + CONFIG_SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SPRING_CONFIGURATION)
            .addAnnotation(generatedAnnotation())
            .addMethod(beanMethod)
            .build();

        return JavaFile.builder(packageName, type).indent("    ").skipJavaLangImports(true).build();
    }

    private static String beanMethodName(final String sourceSimpleName) {

        return Character.toLowerCase(sourceSimpleName.charAt(0)) + sourceSimpleName.substring(1) + BEAN_METHOD_SUFFIX;
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
