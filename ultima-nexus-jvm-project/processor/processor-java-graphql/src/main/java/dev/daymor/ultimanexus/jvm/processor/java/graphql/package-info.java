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
 * Application-framework-neutral GraphQL emission for the Ultima Nexus
 * entity generator.
 *
 * <p>
 * This package owns the schema half of the GraphQL surface: the SDL
 * renderer and writer, the block structure a type is assembled from,
 * the scalar and relationship type mapping, the root query and mutation
 * schema, and the naming a generated resolver builds its field methods
 * on. It also decides, neutrally, which roles of a {@code @Secured}
 * entity each field requires, and refuses at compile time what a
 * generated resolver cannot honour.
 * </p>
 *
 * <p>
 * The schema is what a client actually consumes, and none of it depends
 * on which framework serves it — so nothing here names an application
 * framework, and a {@code ProcessorLayeringTest} guards that. The
 * resolver that binds these names to a runtime lives in that
 * framework's own stack module, which contributes its component
 * annotation through
 * {@link dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtension}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.graphql;

import org.jspecify.annotations.NullMarked;
