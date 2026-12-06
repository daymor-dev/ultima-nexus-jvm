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
 * Jackson-backed adapter for the PATCH body-deserialization SPI.
 *
 * <p>
 * Wraps a Jackson {@code com.fasterxml.jackson.databind.ObjectMapper}
 * as a
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer}
 * so the framework's PATCH parsers
 * ({@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.MergePatchParser}
 * / {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.JsonPatchParser}
 * / {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.MergeDtoPatchParser})
 * can deserialize raw HTTP bodies through the application's
 * existing Jackson configuration.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.jackson.patch;

import org.jspecify.annotations.NullMarked;
