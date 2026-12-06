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

package dev.daymor.ultimanexus.jvm.configuration.spring.pagination;

import java.util.List;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Base64CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination.PageRequestArgumentResolver;

/**
 * Spring Boot auto-configuration that wires the pagination
 * query-parameter argument resolver and the default cursor
 * encoder into Spring MVC.
 *
 * <p>
 * Registers a {@link PageRequestArgumentResolver} so controller
 * methods taking a
 * {@link dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery}
 * parameter receive a fully-bound instance built from
 * {@code ?page=&size=&sort=&after=&before=} query parameters. The
 * default {@link CursorEncoder} bean is a
 * {@link Base64CursorEncoder} backing off via
 * {@link ConditionalOnMissingBean} so applications can supply a
 * signed or encrypted alternative.
 * </p>
 *
 * {@snippet :
 * @Configuration
 * @Import(PaginationAutoConfig.class)
 * public class MyWebConfig {
 *
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    PageRequestArgumentResolver
 * @see    PaginationConfigurationProperties
 * @see    CursorEncoder
 * @since  0.9.0
 */
@AutoConfiguration
@EnableConfigurationProperties(PaginationConfigurationProperties.class)
@ConditionalOnClass(PageRequestArgumentResolver.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class PaginationAutoConfig {

    /**
     * Default cursor encoder. Backs off whenever an application
     * registers its own {@link CursorEncoder} bean (signed,
     * encrypted, alternative wire format, ...).
     *
     * @return The default {@link Base64CursorEncoder}.
     */
    @Bean
    @ConditionalOnMissingBean(CursorEncoder.class)
    public CursorEncoder cursorEncoder() {

        return new Base64CursorEncoder();
    }

    /**
     * Registers the {@link PageRequestArgumentResolver} as a
     * {@link WebMvcConfigurer} that adds the resolver to Spring
     * MVC's argument-resolver chain.
     *
     * @param  properties    The pagination configuration
     *                       properties.
     * @param  cursorEncoder The cursor encoder used to decode
     *                       {@code ?after} / {@code ?before}
     *                       tokens.
     * @return               A {@link WebMvcConfigurer}
     *                       contributing the resolver.
     */
    @Bean
    public WebMvcConfigurer paginationWebMvcConfigurer(
        final PaginationConfigurationProperties properties, final CursorEncoder cursorEncoder) {

        final PageRequestArgumentResolver resolver
            = new PageRequestArgumentResolver(properties.toInfrastructureProperties(), cursorEncoder);
        return new WebMvcConfigurer() {

            @Override
            public void addArgumentResolvers(final List<HandlerMethodArgumentResolver> resolvers) {

                resolvers.add(resolver);
            }
        };
    }
}
