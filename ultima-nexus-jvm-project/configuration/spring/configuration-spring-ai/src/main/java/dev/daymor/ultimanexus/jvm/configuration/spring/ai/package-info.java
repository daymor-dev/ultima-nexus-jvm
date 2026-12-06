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

/**
 * Auto-configuration wiring the framework's AI runtime from
 * {@code ultima-nexus.ai.*}.
 *
 * <p>
 * Registers the Spring AI-backed completion, structured, embedding, and
 * vector-store ports for a generated {@code @CallAi} adapter to inject. Each
 * bean is conditional on the Spring AI bean it needs being present and on the
 * absence of an application-supplied port, so a CI stub or a different AI
 * backend transparently takes over by declaring its own port.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.ai;

import org.jspecify.annotations.NullMarked;
