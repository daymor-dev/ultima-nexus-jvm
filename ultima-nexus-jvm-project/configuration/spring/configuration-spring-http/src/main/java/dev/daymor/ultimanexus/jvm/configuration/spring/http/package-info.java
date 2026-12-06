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
 * Auto-configuration for the framework's outbound HTTP client.
 *
 * <p>
 * Registers the default
 * {@link dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientPort}
 * — the {@code RestClient}-backed implementation — from the
 * {@code ultima-nexus.http.*} properties
 * ({@link dev.daymor.ultimanexus.jvm.configuration.spring.http.HttpClientProperties}),
 * conditional on the absence of an application-supplied client so a
 * different HTTP backend can take over. This is the only module that
 * binds the HTTP feature to a concrete client at runtime; the core
 * contract and the generated adapter stay client-agnostic.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.http;

import org.jspecify.annotations.NullMarked;
