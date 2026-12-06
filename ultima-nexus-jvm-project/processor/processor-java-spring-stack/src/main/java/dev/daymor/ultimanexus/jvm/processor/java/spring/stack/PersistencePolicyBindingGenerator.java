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
import dev.daymor.ultimanexus.jvm.processor.common.persistence.PersistencePolicyDirective;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the {@code {Entity}PersistencePolicyBinding} {@code @Component} — the
 * additive bean that links an entity's generated output-port bean to the
 * {@code @PersistencePolicy} it selected, so the framework's persistence-behavior
 * registrar knows which policy wraps which port.
 *
 * <p>
 * The bean implements the neutral
 * {@code dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistencePortBinding}
 * contract, returning the output-port bean name, the selected retry-policy name,
 * and the two opt-in flags — pure constants read straight from the resolved
 * {@link PersistencePolicyDirective}. It is emitted only when the entity carries
 * a {@code @PersistencePolicy} and has a store-bound output port to wrap; it adds
 * nothing to the port or service shape, so the custom-output-port escape hatch is
 * untouched. A CQRS entity yields one binding per port (read and write) via
 * separate generator instances.
 * </p>
 *
 * {@snippet :
 *
 * PersistencePolicyBindingGenerator gen
 *     = new PersistencePolicyBindingGenerator(metadata, "proc.Name", directive, "orderOutputPort", "");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    PersistenceStackClassNames#PERSISTENCE_PORT_BINDING
 * @since  0.9.0
 */
public final class PersistencePolicyBindingGenerator {

    /** Suffix appended to the entity simple-name to form the binding class. */
    private static final String SUFFIX = "PersistencePolicyBinding";

    /** {@code @Generated.value} attribute name. */
    private static final String GENERATED_VALUE_ATTR = "value";

    /** The constant-return template shared by every accessor. */
    private static final String RETURN_LITERAL = "return $L";

    /** The {@code portBeanName} accessor / constructor-argument name. */
    private static final String PORT_BEAN_NAME = "portBeanName";

    /** The entity metadata driving the generation. */
    private final EntityMetadata metadata;

    /** The canonical name of the invoking processor for {@code @Generated}. */
    private final String processorName;

    /** The resolved policy selection for this entity. */
    private final PersistencePolicyDirective directive;

    /** The Spring bean name of the output port this binding applies to. */
    private final String portBeanName;

    /** The class-name discriminator ({@code ""}, {@code "Read"}, {@code "Write"}) keeping CQRS bindings distinct. */
    private final String discriminator;

    /**
     * Creates a new binding generator.
     *
     * @param metadata      the entity metadata.
     * @param processorName the canonical processor name for {@code @Generated}.
     * @param directive     the resolved {@code @PersistencePolicy} selection.
     * @param portBeanName  the Spring bean name of the output port to bind.
     * @param discriminator the class-name discriminator distinguishing a CQRS
     *                      read binding from a write binding ({@code ""} for the
     *                      single unified port).
     */
    public PersistencePolicyBindingGenerator(
        final EntityMetadata metadata, final String processorName, final PersistencePolicyDirective directive,
        final String portBeanName, final String discriminator) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.processorName = Objects.requireNonNull(processorName, "processorName");
        this.directive = Objects.requireNonNull(directive, "directive");
        this.portBeanName = Objects.requireNonNull(portBeanName, PORT_BEAN_NAME);
        this.discriminator = Objects.requireNonNull(discriminator, "discriminator");
    }

    /**
     * Generates the binding {@code @Component} as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName bindingType
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + discriminator + SUFFIX);

        final TypeSpec type = TypeSpec.classBuilder(bindingType)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(GENERATED_VALUE_ATTR, "$S", processorName)
                .build())
            .addSuperinterface(PersistenceStackClassNames.PERSISTENCE_PORT_BINDING)
            .addMethod(stringAccessor(PORT_BEAN_NAME, portBeanName))
            .addMethod(stringAccessor("policyName", directive.policyName()))
            .addMethod(booleanAccessor("readReplica", directive.readReplica()))
            .addMethod(booleanAccessor("portMetrics", directive.portMetrics()))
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

    private static MethodSpec booleanAccessor(final String name, final boolean value) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addStatement(RETURN_LITERAL, value)
            .build();
    }
}
