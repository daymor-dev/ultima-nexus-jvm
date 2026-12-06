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

import dev.daymor.ultimanexus.jvm.annotation.AiCapability;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

/**
 * Reads a {@code @CallAi} annotation into a neutral {@link AiDirective}, from a
 * language-neutral source model.
 *
 * <p>
 * A capability name that matches no declared constant resolves to
 * {@link AiCapability#COMPLETION} rather than failing the round, so a newer
 * annotation stays readable by an older processor.
 * </p>
 *
 * {@snippet :
 *
 * AiDirective directive = SourceAiDirectiveReader.read(annotation);
 * }
 *
 * @author Malcolm Rozé
 * @see    AiDirective
 * @see    SourceAdapterPlanReader
 * @since  0.9.0
 */
public final class SourceAiDirectiveReader {

    /** The {@code @CallAi} model attribute name. */
    private static final String MODEL_ATTR = "model";

    /** The {@code @CallAi} capability attribute name. */
    private static final String CAPABILITY_ATTR = "capability";

    /** The {@code @CallAi} prompt attribute name. */
    private static final String PROMPT_ATTR = "prompt";

    /** The {@code @CallAi} system attribute name. */
    private static final String SYSTEM_ATTR = "system";

    /** The {@code @CallAi} into attribute name. */
    private static final String INTO_ATTR = "into";

    /** The {@code @CallAi} rag attribute name. */
    private static final String RAG_ATTR = "rag";

    private SourceAiDirectiveReader() {

        // Not instantiable
    }

    /**
     * Reads a {@code @CallAi} annotation into a neutral directive, applying the
     * annotation's defaults for any attribute left unwritten.
     *
     * @param  annotation the {@code @CallAi} annotation.
     * @return            the neutral directive, never {@code null}.
     */
    public static AiDirective read(final SourceAnnotation annotation) {

        return new AiDirective(annotation.stringValue(MODEL_ATTR).orElse(""), capabilityOf(annotation),
            annotation.stringValue(PROMPT_ATTR).orElse(""), annotation.stringValue(SYSTEM_ATTR).orElse(""),
            annotation.stringValue(INTO_ATTR).orElse(""), annotation.booleanValue(RAG_ATTR).orElse(Boolean.FALSE));
    }

    private static AiCapability capabilityOf(final SourceAnnotation annotation) {

        final String name = annotation.enumValue(CAPABILITY_ATTR).orElseGet(AiCapability.COMPLETION::name);

        for (final AiCapability capability: AiCapability.values()) {

            if (capability.name().equals(name)) {

                return capability;
            }
        }
        return AiCapability.COMPLETION;
    }
}
