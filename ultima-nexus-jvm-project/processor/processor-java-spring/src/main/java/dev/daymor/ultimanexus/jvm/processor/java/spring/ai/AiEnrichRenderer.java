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

package dev.daymor.ultimanexus.jvm.processor.java.spring.ai;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.annotation.AiCapability;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AiDirective;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Renders a {@code @CallAi} directive into the JavaPoet statements that
 * enrich a persisted entity through the neutral AI ports.
 *
 * <p>
 * Keeps the AI-specific codegen — prompt rendering, completion-versus-
 * structured selection, and the enrichment target's type — out of the
 * service side-effect weave, so the weave orchestrates side-effects
 * without depending on any one side-effect's vendor-neutral contract
 * types. Mirrors the {@code NotificationSendRenderer} convention.
 * </p>
 *
 * {@snippet :
 *
 * AiEnrichRenderer.appendEnrich(body, metadata, domain, locals);
 * }
 *
 * @author Malcolm Rozé
 * @see    AiDirective
 * @since  0.9.0
 */
@Internal
public final class AiEnrichRenderer {

    private AiEnrichRenderer() {

        // Not instantiable
    }

    /**
     * Returns the free-text completion port type the generated service
     * injects.
     *
     * @return the completion port type.
     */
    public static ClassName completionPortType() {

        return SpringAiClassNames.AI_COMPLETION_PORT;
    }

    /**
     * Returns the typed structured-completion port type the generated service
     * injects.
     *
     * @return the structured port type.
     */
    public static ClassName structuredPortType() {

        return SpringAiClassNames.AI_STRUCTURED_PORT;
    }

    /**
     * Returns whether the entity declares a structured completion.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the declared capability is
     *                  structured.
     */
    public static boolean isStructured(final EntityMetadata metadata) {

        final AiDirective directive = metadata.adapterPlan().aiDirective();
        return directive != null && directive.capability() == AiCapability.STRUCTURED;
    }

    /**
     * Appends the enrichment statements: render the prompt from the
     * persisted model, call the model through the neutral port, write the
     * result into the declared field, and re-persist.
     *
     * @param body     the method body being built.
     * @param metadata the entity metadata carrying the directive.
     * @param domain   the domain type the enriched model re-persists as.
     * @param names    the variable and field names to bind to.
     */
    public static void appendEnrich(
        final CodeBlock.Builder body, final EntityMetadata metadata, final ClassName domain,
        final AiEnrichNames names) {

        final AiDirective directive = directiveOf(metadata);
        final CodeBlock prompt = CodeBlock.of("$T.of($S, $L)", SpringAiClassNames.AI_PROMPT, directive.model(),
            PromptTemplateRenderer.render(directive.prompt(), names.source()));

        if (isStructured(metadata)) {

            final TypeName intoType = intoFieldType(metadata, directive);
            body.addStatement("final $T $N = $N.complete($L, $T.class)", intoType, names.result(),
                names.structuredField(), prompt, intoType);
        } else {

            body.addStatement("final $T $N = $N.complete($L)", ClassName.get(String.class), names.result(),
                names.completionField(), prompt);
        }
        body.addStatement("final $T $N = getOutputPortSave().save($N.toBuilder().$L($N).build())", domain,
            names.enriched(), names.source(), directive.into(), names.result());
    }

    private static AiDirective directiveOf(final EntityMetadata metadata) {

        final AiDirective directive = metadata.adapterPlan().aiDirective();

        if (directive == null) {

            throw new IllegalStateException("AI enrichment requires an @CallAi directive");
        }
        return directive;
    }

    private static TypeName intoFieldType(final EntityMetadata metadata, final AiDirective directive) {

        return metadata.properties()
            .stream()
            .filter(property -> property.fieldName().equals(directive.into()))
            .map(PropertyDescriptor::type)
            .findFirst()
            .orElse(ClassName.get(String.class));
    }

    /**
     * The variable and field names the emitted enrichment statements bind to,
     * grouped so the caller supplies its own naming without a long parameter
     * list.
     *
     * {@snippet :
     *
     * AiEnrichNames names = new AiEnrichNames("result", "aiResult", "enriched", "completion", "structured");
     * }
     *
     * @param  source          the persisted model variable the prompt renders
     *                         from.
     * @param  result          the local the model's answer binds to.
     * @param  enriched        the local the re-persisted model binds to.
     * @param  completionField the field name of the injected completion port.
     * @param  structuredField the field name of the injected structured port.
     * @author                 Malcolm Rozé
     * @since                  0.9.0
     */
    public record AiEnrichNames(
        String source, String result, String enriched, String completionField, String structuredField) {}
}
