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
 * Spring Boot auto-configuration that wires the Jackson-backed
 * PATCH body deserializer.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.jackson.patch.JacksonPatchAutoConfig}
 * registers a
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer}
 * bean backed by the application's
 * {@code com.fasterxml.jackson.databind.ObjectMapper}. Once on the
 * context, it lights up the PATCH parsers from
 * {@code configuration-spring-patch}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.jackson.patch;

import org.jspecify.annotations.NullMarked;
