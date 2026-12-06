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

package dev.daymor.ultimanexus.jvm.configuration.spring.deprecation;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.deprecation.DeprecationHeaderInterceptor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.deprecation.DeprecationWebMvcConfigurer;

/**
 * Spring Boot auto-configuration registering the framework's
 * deprecation-header
 * {@link org.springframework.web.servlet.HandlerInterceptor} and
 * its {@link WebMvcConfigurer} adapter so the
 * {@code @DeprecatedApi}-driven RFC 9745 / RFC 8594 / RFC 8288
 * response headers are emitted automatically on every generated
 * controller method whose entity carries
 * {@code @ApiMeta(deprecated = true)}.
 *
 * <p>
 * Activation is conditional on three things: the framework's
 * {@link DeprecationHeaderInterceptor} on the classpath, the
 * runtime toggle
 * {@code ultima-nexus.openapi.deprecation.enabled} left at its
 * default or set to {@code true}, and the application not having
 * registered its own beans of the same type.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    DeprecationHeaderInterceptor
 * @see    DeprecationWebMvcConfigurer
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(DeprecationHeaderInterceptor.class)
@ConditionalOnProperty(prefix = "ultima-nexus.openapi.deprecation", name = "enabled", matchIfMissing = true)
public class DeprecationAutoConfig {

    /**
     * Registers the framework's default
     * {@link DeprecationHeaderInterceptor} bean. Applications can
     * override by declaring their own bean of the same type.
     *
     * @return the default interceptor
     */
    @Bean
    @ConditionalOnMissingBean
    public DeprecationHeaderInterceptor ultimaNexusDeprecationHeaderInterceptor() {

        return new DeprecationHeaderInterceptor();
    }

    /**
     * Registers a {@link WebMvcConfigurer} that attaches the
     * interceptor to every request path.
     *
     * @param  interceptor the interceptor bean
     * @return             the configurer registering it
     */
    @Bean
    @ConditionalOnMissingBean(DeprecationWebMvcConfigurer.class)
    public WebMvcConfigurer ultimaNexusDeprecationWebMvcConfigurer(final DeprecationHeaderInterceptor interceptor) {

        return new DeprecationWebMvcConfigurer(interceptor);
    }
}
