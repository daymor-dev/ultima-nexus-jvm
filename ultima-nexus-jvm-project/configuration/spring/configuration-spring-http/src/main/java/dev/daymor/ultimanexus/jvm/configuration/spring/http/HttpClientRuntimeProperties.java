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

package dev.daymor.ultimanexus.jvm.configuration.spring.http;

import java.time.Duration;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The outbound HTTP client settings shared by every client under the {@code ultima-nexus.http} prefix.
 *
 * <p>
 * HttpClientRuntimePostProcessor translates each key into the Spring-native setting named on the matching component.
 * The
 * native key keeps working and wins where an application sets both. A key left unset contributes nothing.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.http.connect-timeout = 2s
 * ultima-nexus.http.read-timeout = 10s
 * ultima-nexus.http.redirects = dont-follow
 * ultima-nexus.http.ssl-bundle = partner-client
 * }
 *
 * @param  connectTimeout    the connection timeout; translates into {@code spring.http.clients.connect-timeout}.
 * @param  readTimeout       the read timeout; translates into {@code spring.http.clients.read-timeout}.
 * @param  redirects         how redirects are handled ({@code follow}, {@code follow-when-possible} or
 *                           {@code dont-follow}); translates into {@code spring.http.clients.redirects}.
 * @param  sslBundle         the name of the SSL bundle the clients use; translates into
 *                           {@code spring.http.clients.ssl.bundle}.
 * @param  reactiveConnector the connector the reactive clients use; translates into
 *                           {@code spring.http.clients.reactive.connector}.
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
@ConfigurationProperties(prefix = HttpClientRuntimeProperties.PREFIX)
public record HttpClientRuntimeProperties(
    @Nullable Duration connectTimeout, @Nullable Duration readTimeout, @Nullable String redirects,
    @Nullable String sslBundle, @Nullable String reactiveConnector) {

    /** The configuration-property prefix. */
    public static final String PREFIX = "ultima-nexus.http";
}
