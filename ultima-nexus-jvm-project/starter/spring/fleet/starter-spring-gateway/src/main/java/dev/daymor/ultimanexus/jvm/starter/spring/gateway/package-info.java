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
 * One-dependency starter for a generated API gateway.
 *
 * <p>
 * Brings in the reactive Spring Cloud Gateway server alongside the
 * framework's service-discovery runtime, so a {@code @GenerateGateway}
 * application forwards each declared path prefix to a logical backend
 * service resolved through the registry.
 * </p>
 *
 * <p>
 * The starter carries no code of its own: the routes are emitted by the
 * annotation processor from the application's own declarations, and
 * everything else is configuration the aggregated modules already provide.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.starter.spring.gateway;

import org.jspecify.annotations.NullMarked;
