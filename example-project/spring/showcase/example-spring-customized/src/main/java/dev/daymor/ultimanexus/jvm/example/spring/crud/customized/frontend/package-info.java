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
 * Hand-written Vaadin views that override the generated frontend.
 *
 * <p>
 * A generated list view carries {@code @Route(registerAtStartup = false)}, so a hand-written view
 * claiming the same route wins and replaces it. {@link CustomNotesView} takes over the delivery-note
 * list route to show that the generated frontend is an opt-out default rather than a fixed surface.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.crud.customized.frontend;

import org.jspecify.annotations.NullMarked;
