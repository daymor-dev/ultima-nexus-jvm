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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * The AI capability a {@link CallAi} call uses.
 *
 * <p>
 * Selects which neutral AI port the generated adapter drives: a free-text
 * completion, a typed structured completion bound to the result field's type,
 * or a text embedding stored as a vector. The capability decides the port and
 * the result shape; the rest of {@code @CallAi} (prompt template, target
 * field, retrieval) refines how that capability is invoked.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    CallAi
 * @since  0.9.0
 */
public enum AiCapability {

    /**
     * A free-text completion. The model's text response is written into the
     * {@link CallAi#into()} field, which must be a {@code String}.
     */
    COMPLETION,

    /**
     * A typed, structured completion. The model's response is parsed into the
     * type of the {@link CallAi#into()} field — a record, a value object, or
     * any bean the structured-output converter can bind.
     */
    STRUCTURED,

    /**
     * A text embedding. The {@link CallAi#into()} field's text is embedded
     * into a vector and stored, so the entity becomes searchable by semantic
     * similarity.
     */
    EMBEDDING
}
