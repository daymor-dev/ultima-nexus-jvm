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
 * Focused example of an offline-capable Kotlin Multiplatform frontend.
 *
 * <p>
 * A single entity carrying {@code @GenerateFrontend(backends = "compose", offline = true)} generates
 * both this Spring backend and, into the multiplatform module beside it, the Compose screens, their
 * state holder, a navigation graph, and the offline repository that makes the local store their
 * source of truth.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform;

import org.jspecify.annotations.NullMarked;
