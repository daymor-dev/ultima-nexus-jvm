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
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates a {@code {Entity}CustomSpecResolver} Spring
 * {@code @Component} that lets the generated repository pull a
 * user-defined {@code @Bean Specification<{Entity}Entity>} via
 * an {@code ObjectProvider}.
 *
 * <p>
 * The resolver bean is needed because Spring Data repositories
 * are interfaces and cannot themselves inject framework beans;
 * this thin component holds the
 * {@code ObjectProvider<Specification<E>>} and exposes a single
 * {@code resolve()} method returning the user's bean (or
 * {@code null} when no such bean is defined). The generated
 * repository's {@code customSpec()} default override calls into
 * this resolver via the static {@code holder} field so the
 * repository — which is constructed by Spring Data's proxy
 * machinery and cannot use constructor injection — has a path
 * to the application context's resolver.
 * </p>
 *
 * <p>
 * The resolver registers itself in its own static {@code holder}
 * field on construction (see the generated body) so the generated
 * repository can read the resolver bean from a static path
 * without holding a Spring context reference.
 * </p>
 *
 * {@snippet :
 *
 * CustomSpecResolverGenerator gen = new CustomSpecResolverGenerator(config, "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class CustomSpecResolverGenerator {

    /** Field/parameter name for the {@code ObjectProvider}. */
    private static final String PROVIDER = "provider";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Query configuration the resolver is generated from. */
    private final QueryConfig config;

    /** Canonical processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new resolver-bean generator.
     *
     * @param queryConfig   the query configuration.
     * @param processorName the canonical processor name written
     *                      to {@code @Generated}.
     */
    public CustomSpecResolverGenerator(final QueryConfig queryConfig, final String processorName) {

        this.config = queryConfig;
        this.processorName = processorName;
    }

    /**
     * Generates the resolver bean as a {@link JavaFile}.
     *
     * @return                       the generated Java file.
     * @throws IllegalStateException if {@link QueryConfig#enabled()}
     *                               is {@code false}.
     */
    public JavaFile generate() {

        if (!config.enabled()) {

            throw new IllegalStateException("QueryConfig must be enabled to generate the custom-spec resolver");
        }
        final ClassName entityType = ClassName.get(config.packageName(), config.entityClassSimpleName());
        final ClassName resolverType = ClassName.get(config.packageName(), config.customSpecResolverSimpleName());
        final ParameterizedTypeName specType = ParameterizedTypeName.get(SpringClassNames.SPECIFICATION, entityType);
        final ParameterizedTypeName providerType
            = ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, specType);

        final String beanName = NamingConventions.decapitalize(config.entitySimpleName()) + "CustomSpec";

        final FieldSpec holderField
            = FieldSpec.builder(resolverType, "holder", Modifier.PRIVATE, Modifier.STATIC, Modifier.VOLATILE)
                .addAnnotation(ProcessorClassNames.NULLABLE)
                .build();

        final FieldSpec providerField
            = FieldSpec.builder(providerType, PROVIDER, Modifier.PRIVATE, Modifier.FINAL).build();

        final MethodSpec constructor
            = MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ParameterSpec.builder(providerType, PROVIDER)
                    .addAnnotation(AnnotationSpec
                        .builder(ClassName.get("org.springframework.beans.factory.annotation", "Qualifier"))
                        .addMember(VALUE, "$S", beanName)
                        .build())
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement("this.provider = provider")
                .addStatement("holder = this")
                .build();

        final MethodSpec resolveMethod = MethodSpec.methodBuilder("resolve")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .returns(specType)
            .addStatement("return provider.getIfAvailable()")
            .build();

        final MethodSpec staticResolveMethod = MethodSpec.methodBuilder("resolveCustomSpec")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .returns(specType)
            .beginControlFlow("if (holder == null)")
            .addStatement("return null")
            .endControlFlow()
            .addStatement("return holder.resolve()")
            .build();

        final TypeSpec type = TypeSpec.classBuilder(config.customSpecResolverSimpleName())
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(generatedAnnotation())
            .addField(holderField)
            .addField(providerField)
            .addMethod(constructor)
            .addMethod(resolveMethod)
            .addMethod(staticResolveMethod)
            .build();

        return JavaFile.builder(config.packageName(), type).indent("    ").skipJavaLangImports(true).build();
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
