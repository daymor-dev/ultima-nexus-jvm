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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

import java.util.Objects;

/**
 * A document together with a vector that was computed elsewhere, to be stored
 * without embedding it again.
 *
 * {@snippet :
 *
 * EmbeddedDocument row = new EmbeddedDocument(VectorDocument.of("doc-1", "text"), new float[] {
 *     0.1F, 0.2F
 * });
 * }
 *
 * @param  document the document, never {@code null}.
 * @param  vector   its embedding, never {@code null}; copied on the way in and
 *                  out.
 * @author          Malcolm Rozé
 * @see             PrecomputedVectorPort
 * @since           0.9.0
 */
public record EmbeddedDocument(VectorDocument document, float[] vector) {

    /**
     * Copies the vector.
     */
    public EmbeddedDocument {

        Objects.requireNonNull(document, "document");
        vector = Objects.requireNonNull(vector, "vector").clone();
    }

    @Override
    public float[] vector() {

        return vector.clone();
    }
}
