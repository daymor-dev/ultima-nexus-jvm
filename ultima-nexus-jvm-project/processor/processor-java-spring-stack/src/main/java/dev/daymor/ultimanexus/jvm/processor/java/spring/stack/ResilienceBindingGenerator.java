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
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.resilience.ResilienceDirective;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the {@code {Entity}ResilienceBinding} {@code @Component} — the
 * additive bean that links an entity's generated service bean to the
 * {@code @Resilience} policy it selected, so the framework's resilience
 * registrar knows which limits guard which operation.
 *
 * <p>
 * The bean implements the neutral
 * {@code dev.daymor.ultimanexus.jvm.application.contract.resilience.ResilienceOperationBinding}
 * contract, returning the service bean name and the selected policy name — pure
 * constants read straight from the resolved {@link ResilienceDirective}. It is
 * emitted only when the entity carries a {@code @Resilience}; it adds nothing to
 * the service or controller shape, so every input transport reaching that
 * service shares one allowance without any transport-specific wiring.
 * </p>
 *
 * {@snippet :
 *
 * ResilienceBindingGenerator gen = new ResilienceBindingGenerator(metadata, "proc.Name", directive, "orderService");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    ResilienceStackClassNames#RESILIENCE_OPERATION_BINDING
 * @since  0.9.0
 */
public final class ResilienceBindingGenerator {

    /** Suffix appended to the entity simple-name to form the binding class. */
    private static final String SUFFIX = "ResilienceBinding";

    /** {@code @Generated.value} attribute name. */
    private static final String GENERATED_VALUE_ATTR = "value";

    /** The constant-return template shared by every accessor. */
    private static final String RETURN_LITERAL = "return $L";

    /** The {@code serviceBeanName} accessor / constructor-argument name. */
    private static final String SERVICE_BEAN_NAME = "serviceBeanName";

    /** The entity metadata driving the generation. */
    private final EntityMetadata metadata;

    /** The canonical name of the invoking processor for {@code @Generated}. */
    private final String processorName;

    /** The resolved policy selection for this entity. */
    private final ResilienceDirective directive;

    /** The Spring bean name of the service this binding guards. */
    private final String serviceBeanName;

    /**
     * Creates a new binding generator.
     *
     * @param metadata        the entity metadata.
     * @param processorName   the canonical processor name for
     *                        {@code @Generated}.
     * @param directive       the resolved {@code @Resilience} selection.
     * @param serviceBeanName the Spring bean name of the service to guard.
     */
    public ResilienceBindingGenerator(
        final EntityMetadata metadata, final String processorName, final ResilienceDirective directive,
        final String serviceBeanName) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.processorName = Objects.requireNonNull(processorName, "processorName");
        this.directive = Objects.requireNonNull(directive, "directive");
        this.serviceBeanName = Objects.requireNonNull(serviceBeanName, SERVICE_BEAN_NAME);
    }

    /**
     * Generates the binding {@code @Component} as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName bindingType = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + SUFFIX);

        final TypeSpec type = TypeSpec.classBuilder(bindingType)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(GENERATED_VALUE_ATTR, "$S", processorName)
                .build())
            .addSuperinterface(ResilienceStackClassNames.RESILIENCE_OPERATION_BINDING)
            .addMethod(stringAccessor(SERVICE_BEAN_NAME, serviceBeanName))
            .addMethod(stringAccessor("policyName", directive.policyName()))
            .build();

        return JavaFile.builder(metadata.packageName(), type).indent("    ").skipJavaLangImports(true).build();
    }

    private static MethodSpec stringAccessor(final String name, final String value) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_LITERAL, "\"" + value + "\"")
            .build();
    }
}
