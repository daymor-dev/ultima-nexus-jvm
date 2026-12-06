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
 * Request factory and builders shared by the framework's blocking HTTP clients.
 *
 * <p>
 * Holds
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.http.factory.SchemeRoutingRequestFactory},
 * which keeps a cleartext {@code http://} call on HTTP/1.1 when the JDK
 * {@code HttpClient} backs Spring's {@code RestClient}. The JDK client prefers
 * HTTP/2, and on a cleartext URI that means the {@code Upgrade: h2c}
 * handshake that RFC 9113 deprecated and that many servers and proxies
 * refuse; {@code https://} calls keep HTTP/2, negotiated through ALPN.
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.http.factory.RestClientBuilders}
 * starts each framework {@code RestClient.Builder} from that factory and then
 * applies every {@code RestClientCustomizer}, so the application's own
 * customization has the last word.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.http.factory;

import org.jspecify.annotations.NullMarked;
