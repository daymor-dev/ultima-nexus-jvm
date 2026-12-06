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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import org.springframework.security.config.web.server.ServerHttpSecurity;

/**
 * Extension point for contributing extra configuration to the framework's
 * reactive {@code SecurityWebFilterChain}.
 *
 * <p>
 * The reactive peer of {@link HttpSecurityCustomizer}. Every customizer
 * bean is applied before the chain is built, so a customizer can add
 * filters or wire an authentication mechanism the framework does not
 * install itself.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * ServerHttpSecurityCustomizer basicAuthCustomizer() {
 *
 *     return http -> http.httpBasic(Customizer.withDefaults());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpSecurityCustomizer
 * @since  0.9.0
 */
@FunctionalInterface
public interface ServerHttpSecurityCustomizer {

    /**
     * Applies this customizer's configuration to the reactive DSL.
     *
     * @param http The reactive Spring Security DSL builder.
     */
    void customize(ServerHttpSecurity http);
}
