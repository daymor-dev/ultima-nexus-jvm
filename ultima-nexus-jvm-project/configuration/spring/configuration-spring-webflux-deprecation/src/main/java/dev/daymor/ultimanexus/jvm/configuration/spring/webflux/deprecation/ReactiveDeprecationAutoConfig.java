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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.deprecation;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.reactive.HandlerMapping;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.deprecation.DeprecationHeaderWebFilter;

/**
 * Registers the {@link DeprecationHeaderWebFilter} on a reactive web application.
 *
 * <p>
 * The servlet stack registers a {@code HandlerInterceptor} for the same headers; WebFlux never calls one, so a
 * reactive application would silently emit none. The filter is switched off with
 * {@code ultima-nexus.openapi.deprecation.enabled=false}, the property the servlet side reads.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(DeprecationHeaderWebFilter.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@ConditionalOnProperty(prefix = "ultima-nexus.openapi.deprecation", name = "enabled", matchIfMissing = true)
public class ReactiveDeprecationAutoConfig {

    /**
     * Registers the filter.
     *
     * @param  handlerMapping the annotated-controller mapping the dispatcher resolves handlers with.
     * @return                the filter.
     */
    @Bean
    @ConditionalOnMissingBean
    public DeprecationHeaderWebFilter ultimaNexusDeprecationHeaderWebFilter(
        @Qualifier("requestMappingHandlerMapping") final HandlerMapping handlerMapping) {

        return new DeprecationHeaderWebFilter(handlerMapping);
    }
}
