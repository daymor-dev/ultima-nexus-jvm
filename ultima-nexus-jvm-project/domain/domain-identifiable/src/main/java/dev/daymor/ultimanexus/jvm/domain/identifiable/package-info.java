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
 * Provides the foundational identity abstraction for the domain layer.
 *
 * <p>
 * This package contains the
 * {@link dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable}
 * interface, which defines the identity contract that all persistent
 * domain entities must implement. It sits at the innermost layer of
 * the hexagonal architecture and has no external dependencies beyond
 * the Java standard library.
 * </p>
 *
 * <p>
 * {@code Identifiable} is referenced across every layer of the Ultima
 * Nexus framework — from application ports and contracts to
 * infrastructure repositories and controllers — making it the most
 * fundamental type in the framework's type hierarchy.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.domain.identifiable;

import org.jspecify.annotations.NullMarked;
