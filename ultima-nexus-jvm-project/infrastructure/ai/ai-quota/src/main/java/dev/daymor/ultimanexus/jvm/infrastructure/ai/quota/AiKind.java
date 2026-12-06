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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

/**
 * Which counter of a model a request is counted against.
 *
 * {@snippet :
 *
 * AiKind kind = AiKind.EMBEDDING;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum AiKind {

    /** A chat completion, free text or structured. */
    COMPLETION,

    /** An embedding request. */
    EMBEDDING
}
