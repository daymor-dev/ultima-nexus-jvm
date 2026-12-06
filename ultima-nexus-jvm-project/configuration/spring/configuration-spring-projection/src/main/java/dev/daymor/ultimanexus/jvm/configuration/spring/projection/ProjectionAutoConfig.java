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

package dev.daymor.ultimanexus.jvm.configuration.spring.projection;

import java.util.List;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.application.contract.projection.ProjectionLeafRegistries;
import dev.daymor.ultimanexus.jvm.application.contract.projection.ProjectionLeafRegistryHolder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.projection.OnTheFlyProjectionResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection.FieldsParam;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection.FieldsParamArgumentResolver;

/**
 * Spring Boot auto-configuration that wires the on-the-fly
 * {@code ?fields=} infrastructure into a Spring MVC application.
 *
 * <p>
 * Three beans are registered, all with
 * {@link ConditionalOnMissingBean} so applications can override
 * any of them:
 * </p>
 * <ul>
 * <li>{@link FieldsParamArgumentResolver} — Spring MVC argument
 * resolver binding {@code ?fields=} into a {@link FieldsParam}
 * for any controller method declaring such a parameter;
 * registered into Spring MVC's resolver chain via a
 * {@link WebMvcConfigurer}.</li>
 * <li>{@link OnTheFlyProjectionResolver} — Criteria-based query
 * executor that converts a parsed
 * {@code FieldsParam} + {@link ProjectionLeafRegistries#find(Class)}
 * lookup result into a paginated {@code Page<Map<String,Object>>}
 * response.</li>
 * <li>{@link ProjectionLeafRegistries} — application-scoped
 * lookup map populated from every
 * {@link ProjectionLeafRegistryHolder} bean Spring discovers in
 * the context. Generated code emits one holder per
 * {@code @Queryable} entity.</li>
 * </ul>
 *
 * <p>
 * Active whenever the on-the-fly resolver class is on the
 * classpath ({@link ConditionalOnClass} on
 * {@link OnTheFlyProjectionResolver}); applications that don't
 * use the projection vertical never instantiate any of these
 * beans.
 * </p>
 *
 * {@snippet :
 * @Configuration
 * @Import(ProjectionAutoConfig.class)
 * public class MyWebConfig {
 *
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FieldsParamArgumentResolver
 * @see    OnTheFlyProjectionResolver
 * @see    ProjectionLeafRegistries
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(OnTheFlyProjectionResolver.class)
public class ProjectionAutoConfig {

    /**
     * Default {@link FieldsParamArgumentResolver} bean. Backs
     * off when the application supplies its own.
     *
     * @return the default resolver.
     */
    @Bean
    @ConditionalOnMissingBean
    public FieldsParamArgumentResolver fieldsParamArgumentResolver() {

        return new FieldsParamArgumentResolver();
    }

    /**
     * Default {@link OnTheFlyProjectionResolver} bean. Backs
     * off when the application supplies its own.
     *
     * @return the default resolver.
     */
    @Bean
    @ConditionalOnMissingBean
    public OnTheFlyProjectionResolver onTheFlyProjectionResolver() {

        return new OnTheFlyProjectionResolver();
    }

    /**
     * Default {@link ProjectionLeafRegistries} bean populated
     * from every {@link ProjectionLeafRegistryHolder} the
     * application context exposes. Backs off when the
     * application supplies its own.
     *
     * @param  holders the holder beans Spring discovers in the
     *                 application context.
     * @return         the populated registry lookup map.
     */
    @Bean
    @ConditionalOnMissingBean
    public ProjectionLeafRegistries projectionLeafRegistries(final List<ProjectionLeafRegistryHolder<?>> holders) {

        return new ProjectionLeafRegistries(holders);
    }

    /**
     * Registers the {@link FieldsParamArgumentResolver} into
     * Spring MVC's argument-resolver chain via a
     * {@link WebMvcConfigurer}.
     *
     * @param  resolver the resolver bean.
     * @return          a {@link WebMvcConfigurer} contributing
     *                  the resolver.
     */
    @Bean
    public WebMvcConfigurer projectionWebMvcConfigurer(final FieldsParamArgumentResolver resolver) {

        return new WebMvcConfigurer() {

            @Override
            public void addArgumentResolvers(final List<HandlerMethodArgumentResolver> resolvers) {

                resolvers.add(resolver);
            }
        };
    }
}
