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

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Centralised {@link ClassName} constants for the framework's
 * vendor-neutral AI types emitted into generated code.
 *
 * <p>
 * Mirrors the {@code SpringHttpClassNames} convention: the AI output
 * adapter and enrichment generators reference these constants rather than
 * inlining {@code ClassName.get(package, name)} string pairs.
 * </p>
 *
 * {@snippet :
 * FieldSpec.builder(SpringAiClassNames.AI_COMPLETION_PORT, "aiCompletionPort").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    "dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort"
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.DataClass")
public final class SpringAiClassNames {

    /** {@code AiCompletionPort} — the free-text completion seam. */
    public static final ClassName AI_COMPLETION_PORT = ClassName.get(Packages.CONTRACT_AI, "AiCompletionPort");

    /** {@code AiStructuredPort} — the typed structured-completion seam. */
    public static final ClassName AI_STRUCTURED_PORT = ClassName.get(Packages.CONTRACT_AI, "AiStructuredPort");

    /** {@code EmbeddingPort} — the text-to-vector embedding seam. */
    public static final ClassName EMBEDDING_PORT = ClassName.get(Packages.CONTRACT_AI, "EmbeddingPort");

    /** {@code VectorStorePort} — the vector add / similarity-search seam. */
    public static final ClassName VECTOR_STORE_PORT = ClassName.get(Packages.CONTRACT_AI, "VectorStorePort");

    /** {@code AiPrompt} — the vendor-neutral prompt carrier. */
    public static final ClassName AI_PROMPT = ClassName.get(Packages.CONTRACT_AI, "AiPrompt");

    /** {@code VectorDocument} — the vendor-neutral vector-document carrier. */
    public static final ClassName VECTOR_DOCUMENT = ClassName.get(Packages.CONTRACT_AI, "VectorDocument");

    private SpringAiClassNames() {

        // Not instantiable
    }

    /**
     * Package-name constants used by the outer class fields. Nested to
     * mirror the {@code SpringHttpClassNames.Packages} convention.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** Application-layer AI contract package. */
        static final String CONTRACT_AI = "dev.daymor.ultimanexus.jvm.application.contract.ai";

        private Packages() {

            // Not instantiable
        }
    }
}
