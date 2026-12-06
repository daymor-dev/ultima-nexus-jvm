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
 * Vendor-neutral contracts for the framework's generated typed API client.
 *
 * <p>
 * Defines the framework-agnostic surface a generated consumer-facing client
 * depends on and the infrastructure layer implements per HTTP backend:
 * {@link dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport}
 * (the single send seam),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.client.ClientRequest}
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.client.ClientResponse}
 * (the neutral request / response carriers with path-template, query-parameter,
 * and header support),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.client.ClientMethod}
 * (the method enum),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.client.ClientMiddleware}
 * (the cross-cutting interceptor chain), and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.client.ClientException}
 * with
 * {@link dev.daymor.ultimanexus.jvm.application.contract.client.ClientProblemDetail}
 * (the neutral failure carrying a decoded RFC 9457 problem document). No type
 * here depends on Spring or any concrete HTTP client, so a generated client
 * runs unchanged against the Spring {@code RestClient} transport inside a
 * monorepo application and against the JDK {@code HttpClient} transport in a
 * standalone multi-repo consumer.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.client;

import org.jspecify.annotations.NullMarked;
