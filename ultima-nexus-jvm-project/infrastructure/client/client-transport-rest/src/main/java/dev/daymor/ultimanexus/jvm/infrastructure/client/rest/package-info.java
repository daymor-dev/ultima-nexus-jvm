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
 * Spring {@code RestClient} transport for the framework's generated typed
 * client.
 *
 * <p>
 * Provides
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport},
 * the default
 * {@link dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport}
 * in the fullstack-monorepo topology. It fulfils the neutral transport with
 * Spring's {@code RestClient} — resolving a logical service to its base URL,
 * binding path variables and query parameters, and decoding an RFC 9457 problem
 * document from a failed response — so a generated client depends only on the
 * neutral contract while running against a fully-featured Spring HTTP stack.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.client.rest;

import org.jspecify.annotations.NullMarked;
