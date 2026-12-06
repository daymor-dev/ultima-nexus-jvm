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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.pagination;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.reactive.config.WebFluxConfigurer;
import org.springframework.web.reactive.result.method.annotation.ArgumentResolverConfigurer;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Base64CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.pagination.ReactivePageRequestArgumentResolver;

/**
 * Spring Boot auto-configuration registering the framework's
 * {@link ReactivePageRequestArgumentResolver} on WebFlux, so a reactive
 * controller can declare a {@link FindAllQuery} parameter and receive the
 * request's pagination, ordering, and fetch plan.
 *
 * <p>
 * This lives in its own module rather than beside the servlet pagination
 * auto-configuration for a reason worth stating: that module depends on Spring
 * MVC and JPA, and putting it on a reactive application's classpath would make
 * Spring Boot see a servlet stack and try to start a servlet web server. A
 * reactive application therefore takes this module, and nothing servlet-shaped
 * comes with it.
 * </p>
 *
 * <p>
 * What the two configurations do share is the parameter grammar itself, which
 * lives in one parser — so opting an application into WebFlux does not change
 * what {@code ?page=&size=&sort=&cursor=&after=} mean.
 * </p>
 *
 * {@snippet :
 * # application.properties (showing every default)
 * # ultima-nexus.pagination.default-size = 10
 * # ultima-nexus.pagination.max-size = 100
 * # ultima-nexus.pagination.default-request-total = true
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactivePageRequestArgumentResolver
 * @see    ReactivePaginationProperties
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@ConditionalOnClass(ReactivePageRequestArgumentResolver.class)
@EnableConfigurationProperties(ReactivePaginationProperties.class)
public class ReactivePaginationAutoConfig {

    /**
     * Default cursor encoder. Backs off whenever an application registers its
     * own {@link CursorEncoder} bean (signed, encrypted, alternative wire
     * format, ...).
     *
     * @return The default {@link Base64CursorEncoder}.
     */
    @Bean
    @ConditionalOnMissingBean(CursorEncoder.class)
    public CursorEncoder cursorEncoder() {

        return new Base64CursorEncoder();
    }

    /**
     * Contributes the reactive page-request resolver to WebFlux's
     * argument-resolver chain.
     *
     * @param  properties    The pagination configuration properties.
     * @param  cursorEncoder The cursor encoder used to decode {@code ?after} /
     *                       {@code ?before} tokens.
     * @return               A {@link WebFluxConfigurer} contributing the
     *                       resolver.
     */
    @Bean
    public WebFluxConfigurer paginationWebFluxConfigurer(
        final ReactivePaginationProperties properties, final CursorEncoder cursorEncoder) {

        final ReactivePageRequestArgumentResolver resolver
            = new ReactivePageRequestArgumentResolver(properties.toInfrastructureProperties(), cursorEncoder);

        return new WebFluxConfigurer() {

            @Override
            public void configureArgumentResolvers(final ArgumentResolverConfigurer configurer) {

                configurer.addCustomResolver(resolver);
            }
        };
    }
}
