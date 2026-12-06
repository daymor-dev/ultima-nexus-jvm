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
 * {@code <Entity>ProjectionLeafRegistryConfig} Spring
 * {@code @Configuration} class exposing one {@code @Bean}
 * method that returns a
 * {@code ProjectionLeafRegistryHolder<<Entity>Entity>} pairing
 * the entity class with the {@code INSTANCE} constant of its
 * generated registry (see
 * {@link EntityProjectionLeafRegistryGenerator}).
 *
 * <p>
 * The {@code dev.daymor.ultimanexus.jvm.configuration.spring.projection.ProjectionAutoConfig
 * ProjectionAutoConfig} bean
 * {@code projectionLeafRegistries(List<ProjectionLeafRegistryHolder<?>>)}
 * collects every such holder Spring discovers in the application
 * context and assembles the
 * {@code Class<?> → ProjectionLeafRegistry} lookup map the
 * on-the-fly {@code ?fields=} resolver consults at request
 * time. Generating one holder bean per {@code @Queryable}
 * entity keeps the registration mechanism explicit (no classpath
 * scanning, no reflection at startup) and lets applications
 * exclude an entity from {@code ?fields=} support by adding a
 * standard Spring exclusion filter.
 * </p>
 *
 * {@snippet :
 *
 * EntityProjectionLeafRegistryHolderBeanGenerator gen
 *     = new EntityProjectionLeafRegistryHolderBeanGenerator(metadata, config, "proc.Name");
 *
 * JavaFile file = gen.generate();
 *
 * // Produces:
 * // @Configuration
 * // public class CompanyProjectionLeafRegistryConfig {
 * //
 * //     @Bean
 * //     public ProjectionLeafRegistryHolder<CompanyEntity> companyProjectionLeafRegistryHolder() {
 * //         return new ProjectionLeafRegistryHolder<>(
 * //             CompanyEntity.class, CompanyProjectionLeafRegistry.INSTANCE);
 * //     }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityProjectionLeafRegistryGenerator
 * @since  0.9.0
 */
@SuppressWarnings("PMD.LongVariable")
public final class EntityProjectionLeafRegistryHolderBeanGenerator {

    /** FQN of Spring's {@code org.springframework.context.annotation} package. */
    private static final String SPRING_CONTEXT_ANNOTATION_PACKAGE = "org.springframework.context.annotation";

    /** Simple name of the runtime holder type the generated bean returns. */
    private static final String HOLDER_SIMPLE_NAME = "ProjectionLeafRegistryHolder";

    /** FQN of the runtime holder type the generated bean returns. */
    private static final ClassName PROJECTION_LEAF_REGISTRY_HOLDER
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.projection", HOLDER_SIMPLE_NAME);

    /** FQN of Spring's {@code @Configuration} annotation. */
    private static final ClassName SPRING_CONFIGURATION
        = ClassName.get(SPRING_CONTEXT_ANNOTATION_PACKAGE, "Configuration");

    /** FQN of Spring's {@code @Bean} annotation. */
    private static final ClassName SPRING_BEAN = ClassName.get(SPRING_CONTEXT_ANNOTATION_PACKAGE, "Bean");

    /** Suffix appended to a source POJO's simple name to derive its generated entity class. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** Suffix appended to a source POJO's simple name to derive the holder-bean configuration class. */
    private static final String CONFIG_SUFFIX = "ProjectionLeafRegistryConfig";

    /** Suffix appended to a source POJO's simple name to derive the bean method name. */
    private static final String BEAN_METHOD_SUFFIX = HOLDER_SIMPLE_NAME;

    /** Suffix appended to a source POJO's simple name to derive the registry constant class. */
    private static final String REGISTRY_SUFFIX = "ProjectionLeafRegistry";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Entity metadata the generator reads the source package + simple name from. */
    private final EntityMetadata metadata;

    /** Query configuration (must be enabled — same gate as the leaf-registry generator). */
    private final QueryConfig config;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new holder-bean generator.
     *
     * @param entityMetadata the entity metadata supplying the
     *                       package + simple name.
     * @param queryConfig    the query configuration; must be
     *                       {@linkplain QueryConfig#enabled() enabled}.
     * @param processorName  the canonical processor name written
     *                       to {@code @Generated}.
     */
    public EntityProjectionLeafRegistryHolderBeanGenerator(
        final EntityMetadata entityMetadata, final QueryConfig queryConfig, final String processorName) {

        this.metadata = entityMetadata;
        this.config = queryConfig;
        this.processorName = processorName;
    }

    /**
     * Generates the holder-bean configuration class as a
     * {@link JavaFile}.
     *
     * @return                       the generated Java file.
     * @throws IllegalStateException if {@link QueryConfig#enabled()}
     *                               is {@code false}.
     */
    public JavaFile generate() {

        if (!config.enabled()) {

            throw new IllegalStateException(
                "QueryConfig must be enabled to generate the projection-leaf-registry holder bean");
        }
        final String sourceSimpleName = metadata.entitySimpleName();
        final String packageName = metadata.packageName();
        final ClassName entityClass = ClassName.get(packageName, sourceSimpleName + ENTITY_SUFFIX);
        final ClassName registryClass = ClassName.get(packageName, sourceSimpleName + REGISTRY_SUFFIX);
        final ParameterizedTypeName holderType
            = ParameterizedTypeName.get(PROJECTION_LEAF_REGISTRY_HOLDER, entityClass);

        final MethodSpec beanMethod = MethodSpec.methodBuilder(beanMethodName(sourceSimpleName))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SPRING_BEAN)
            .returns(holderType)
            .addStatement("return new $T<>($T.class, $T.INSTANCE)", PROJECTION_LEAF_REGISTRY_HOLDER, entityClass,
                registryClass)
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
