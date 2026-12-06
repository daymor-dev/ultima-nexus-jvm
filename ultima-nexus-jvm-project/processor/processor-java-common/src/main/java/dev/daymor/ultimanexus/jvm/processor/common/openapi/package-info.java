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
 * Vendor-neutral OpenAPI status-code policy.
 *
 * <p>
 * The framework's controller code-generator decides which HTTP
 * status codes a given CRUD operation can produce — driven by the
 * operation kind, whether the path carries an entity identifier,
 * whether the body is validated, whether ETag preconditions are in
 * play, and the security posture. That policy lives here so it is
 * independent of any specific persistence backend or web framework
 * and can be reused by future tiers (jOOQ, JDBC, Mongo).
 * </p>
 *
 * <p>
 * The Spring-specific OpenAPI weave in
 * {@code processor-java-spring} consumes the
 * {@link dev.daymor.ultimanexus.jvm.processor.common.openapi.ResponseCodeRegistry}
 * SPI to attach Swagger {@code @ApiResponses} annotations to every
 * generated controller method.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import org.jspecify.annotations.NullMarked;
