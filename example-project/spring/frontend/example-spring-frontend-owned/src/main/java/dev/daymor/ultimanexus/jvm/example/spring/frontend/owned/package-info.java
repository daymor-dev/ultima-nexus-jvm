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
 * Focused annotation-driven example demonstrating a generated frontend over an owned entity.
 *
 * <p>
 * A single {@code @OwnedBy} entity with {@code @GenerateFrontend} shows the generated Vaadin and htmx
 * views following row ownership: each row offers Edit and Delete only to the viewer who may write it,
 * and the owner is never a form input.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.frontend.owned;

import org.jspecify.annotations.NullMarked;
