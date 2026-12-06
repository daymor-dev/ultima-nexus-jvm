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
 * Spring Boot auto-configuration for the framework's generated typed clients.
 *
 * <p>
 * Registers the {@code RestClient}-backed
 * {@link dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport}
 * and the Jackson-backed
 * {@link dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec} as
 * defaults, composes every
 * {@link dev.daymor.ultimanexus.jvm.application.contract.client.ClientMiddleware}
 * bean around the transport in {@code @Order} order, and binds the
 * {@code ultima-nexus.client.*} per-service base URLs. A monorepo application
 * wires its generated clients with no code, while an alternative transport or
 * codec takes over simply by declaring its own bean.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.client;

import org.jspecify.annotations.NullMarked;
