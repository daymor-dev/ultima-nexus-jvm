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

import java.time.Duration;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.web.server.ServerHttpSecurity.HeaderSpec;
import org.springframework.security.web.server.header.XFrameOptionsServerHttpHeadersWriter.Mode;

import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties.FrameOptionsPolicy;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties.HstsProperties;

/**
 * Applies the configured security headers to the reactive chain.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveChainHeaders {

    private ReactiveChainHeaders() {

        // Not instantiable
    }

    /**
     * Applies frame options, content security policy and HSTS.
     *
     * @param headers    The header spec of the chain.
     * @param properties The chain's properties.
     */
    static void configure(final HeaderSpec headers, final SecurityFilterChainProperties properties) {

        headers.frameOptions(frameOptionsCustomizer(properties.frameOptions()));

        final String csp = properties.contentSecurityPolicy();

        if (csp != null && !csp.isBlank()) {

            headers.contentSecurityPolicy(policy -> policy.policyDirectives(csp));
        }

        final HstsProperties hsts = properties.hsts();

        if (hsts != null && hsts.enabled()) {

            headers.hsts(hstsConfig -> hstsConfig.includeSubdomains(hsts.includeSubdomains())
                .maxAge(Duration.ofSeconds(hsts.maxAgeSeconds()))
                .preload(hsts.preload()));
        } else {

            headers.hsts(HeaderSpec.HstsSpec::disable);
        }
    }

    private static Customizer<HeaderSpec.FrameOptionsSpec> frameOptionsCustomizer(final FrameOptionsPolicy policy) {

        return switch (policy) {

            case DISABLED -> HeaderSpec.FrameOptionsSpec::disable;
            case SAMEORIGIN -> frameOptions -> frameOptions.mode(Mode.SAMEORIGIN);
            case DENY -> frameOptions -> frameOptions.mode(Mode.DENY);
        };
    }
}
