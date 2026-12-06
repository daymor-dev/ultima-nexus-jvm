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
 * Spring-aware annotation processors and code generators for the
 * Ultima Nexus hexagonal architecture layers.
 *
 * <p>
 * This package contains generators and processors that produce
 * Spring components (repositories, output ports, services, input
 * adapters, and controllers) from annotated domain types. All
 * Spring type references use string-based {@code ClassName}
 * constants to avoid compile-time dependencies on Spring
 * libraries.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.spring;

import org.jspecify.annotations.NullMarked;
