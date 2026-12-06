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
 * JDK {@code HttpClient} transport for the framework's generated typed client.
 *
 * <p>
 * Provides
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.client.jdk.JdkHttpClientTransport},
 * the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport}
 * for the standalone / multi-repo topology. It fulfils the neutral transport
 * with the JDK {@code java.net.http.HttpClient} and a Jackson JSON codec and has
 * no Spring dependency, so a generated client can be dropped into a plain Java
 * consumer pointed at a remote backend — the same generated client that runs on
 * the Spring transport inside a monorepo application.
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.client.jdk.JdkHttpClientStreamTransport}
 * is its long-lived peer, opening a service's Server-Sent-Events change feed,
 * and {@link dev.daymor.ultimanexus.jvm.infrastructure.client.jdk.JdkServiceEndpoint}
 * carries each service's address and timeouts.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.client.jdk;

import org.jspecify.annotations.NullMarked;
