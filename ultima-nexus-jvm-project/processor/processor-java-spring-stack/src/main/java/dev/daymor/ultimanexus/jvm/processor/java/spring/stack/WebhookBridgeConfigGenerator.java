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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the configuration naming the entities offered as managed
 * webhooks.
 *
 * <p>
 * One is emitted per application, publishing every entity that offers managed
 * webhooks as a {@code WebhookSubscribableTypes} bean. That set is fixed at
 * compile time on purpose: an event from an entity nobody declared
 * subscribable is never offered outside, so adding an internal event cannot
 * silently widen what external systems receive.
 * </p>
 *
 * <p>
 * The generated code carries only that compile-time fact. Which event bridge
 * offers the events — the blocking one or the non-blocking one — is decided
 * by the stack's own auto-configuration, which wires it once this bean is
 * present. Without this configuration the registry would still accept
 * subscriptions and the pipeline would still drain, but nothing would ever
 * be enqueued, so every subscription would stay permanently silent.
 * </p>
 *
 * {@snippet :
 *
 * WebhookBridgeConfigGenerator gen = new WebhookBridgeConfigGenerator("com.example", List.of("Order"), "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookStackClassNames
 * @since  0.9.0
 */
public final class WebhookBridgeConfigGenerator {

    /** The generated configuration's class name. */
    private static final String CLASS_NAME = "WebhookBridgeConfig";

    /** The {@code @Generated.value} attribute name. */
    private static final String VALUE = "value";

    /** The package the generated configuration is emitted into. */
    private final String packageName;

    /** The entity simple names offered as managed webhooks. */
    private final List<String> subscribableTypes;

    /** The canonical processor name forwarded to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a bridge-configuration generator.
     *
     * @param packageName       the package to emit into.
     * @param subscribableTypes the entity names offered as webhooks.
     * @param processorName     the canonical processor name for
     *                          {@code @Generated}.
     */
    public WebhookBridgeConfigGenerator(
        final String packageName, final List<String> subscribableTypes, final String processorName) {

        this.packageName = Objects.requireNonNull(packageName, "packageName");
        // Declaration order decides nothing at runtime, but keeping it makes the emitted source stable across
        // builds, which is what lets a generated-source diff be a meaningful correctness check.
        this.subscribableTypes = List.copyOf(Objects.requireNonNull(subscribableTypes, "subscribableTypes"));
        this.processorName = Objects.requireNonNull(processorName, "processorName");
    }

    /**
     * Generates the bridge configuration as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        // Not final: Spring refuses to start on a final @Configuration class, because it cannot subclass it to
        // intercept the bean methods.
        final TypeSpec type = TypeSpec.classBuilder(CLASS_NAME)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.CONFIGURATION)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addMethod(subscribableTypesBean())
            .build();

        return JavaFile.builder(packageName, type).indent("    ").skipJavaLangImports(true).build();
    }

    private MethodSpec subscribableTypesBean() {

        return MethodSpec.methodBuilder("ultimaNexusWebhookSubscribableTypes")
            .addAnnotation(SpringClassNames.BEAN)
            .addModifiers(Modifier.PUBLIC)
            .returns(WebhookStackClassNames.SUBSCRIBABLE_TYPES)
            .addStatement("return new $T($T.of($L))", WebhookStackClassNames.SUBSCRIBABLE_TYPES,
                ClassName.get(Set.class), typeLiterals())
            .build();
    }

    private CodeBlock typeLiterals() {

        final List<CodeBlock> literals = new ArrayList<>(subscribableTypes.size());

        for (final String type: subscribableTypes) {

            literals.add(CodeBlock.of("$S", type));
        }
        return CodeBlock.join(literals, ", ");
    }
}
