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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.AiCapability;

/**
 * The neutral, library-free reading of an entity's {@code @CallAi}.
 *
 * <p>
 * Carried on {@link AdapterPlan} when the AI output adapter is present, this
 * record holds everything the generator needs to emit the AI call without
 * re-reading the annotation: the logical {@code model}, the {@link AiCapability
 * capability}, the user-message {@code prompt} template (with
 * {@code {field}} placeholders) and {@code system} message, the {@code into}
 * field the result is written to, and whether the completion is
 * {@code rag}-augmented. No Spring AI type appears here, so the layering
 * guard stays green.
 * </p>
 *
 * {@snippet :
 * AdapterPlan plan = SourceAdapterPlanReader.resolve(typeElement);
 * AiDirective ai = plan.aiDirective();
 *
 * if (ai != null && ai.capability() == AiCapability.COMPLETION) {
 *
 *     // emit a free-text completion writing into ai.into()
 * }
 * }
 *
 * @param  model      the logical model name, resolved at runtime.
 * @param  capability the AI capability selecting the port and result shape.
 * @param  prompt     the user-message template with {@code {field}}
 *                    placeholders; empty embeds the {@code into} field for
 *                    {@link AiCapability#EMBEDDING}.
 * @param  system     the system message, empty when none.
 * @param  into       the field the result is written to.
 * @param  rag        whether the completion is retrieval-augmented.
 * @author            Malcolm Rozé
 * @see               AdapterPlan
 * @see               AiCapability
 * @since             0.9.0
 */
public record AiDirective(
    String model, AiCapability capability, String prompt, String system, String into, boolean rag) {

    /**
     * Canonical constructor enforcing non-null components.
     *
     * @param model      the logical model name.
     * @param capability the AI capability.
     * @param prompt     the user-message template.
     * @param system     the system message.
     * @param into       the result field name.
     * @param rag        whether the completion is retrieval-augmented.
     */
    public AiDirective {

        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(capability, "capability");
        Objects.requireNonNull(prompt, "prompt");
        Objects.requireNonNull(system, "system");
        Objects.requireNonNull(into, "into");
    }
}
