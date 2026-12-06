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

import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Base64CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.AggregateExecutorHolder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination.FetchPlanResolverHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link PaginationAutoConfig} verifying the bean
 * wiring and conditional-on-bean / conditional-on-class semantics.
 *
 * <p>
 * Uses Spring Boot's {@link WebApplicationContextRunner} — a servlet web
 * context, because the auto-configuration contributes a Spring MVC
 * argument-resolver and therefore only applies on a servlet stack — so each
 * scenario boots a tiny isolated context with only the auto-configuration
 * under test (and any user-supplied beans the scenario provides). The tests
 * cover:
 * </p>
 * <ul>
 * <li>Default {@link Base64CursorEncoder} registered when no user
 * encoder is present.</li>
 * <li>User-supplied {@link CursorEncoder} backs off the default
 * (via {@code @ConditionalOnMissingBean}).</li>
 * <li>{@link FetchPlanResolverHolder} registers only when an
 * {@link EntityManagerFactory} bean is present.</li>
 * <li>The {@link FetchPlanResolverHolder} bean backs off when the
 * user supplies their own.</li>
 * <li>{@link AggregateExecutorHolder} is NOT registered by this
 * auto-config — it lives in {@code FilterAutoConfig} instead. This
 * regression guard prevents an accidental re-registration.</li>
 * <li>The MVC argument-resolver {@link WebMvcConfigurer} bean
 * registers unconditionally.</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PaginationAutoConfigTest {

    /** The auto-context runner with the auto-config under test. */
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(PaginationAutoConfig.class, JpaPaginationAutoConfig.class));

    @Test
    void shouldRegisterDefaultBase64CursorEncoderWhenNoUserBean() {

        runner.run(context -> assertThat(context).hasSingleBean(CursorEncoder.class)
            .getBean(CursorEncoder.class)
            .isInstanceOf(Base64CursorEncoder.class));
    }

    @Test
    void shouldBackOffDefaultCursorEncoderWhenUserBeanPresent() {

        runner.withUserConfiguration(UserCursorEncoderConfig.class)
            .run(context -> assertThat(context).hasSingleBean(CursorEncoder.class)
                .getBean(CursorEncoder.class)
                .isNotInstanceOf(Base64CursorEncoder.class));
    }

    @Test
    void shouldRegisterPaginationWebMvcConfigurer() {

        runner.run(context -> assertThat(context).hasSingleBean(WebMvcConfigurer.class));
    }

    @Test
    void shouldNotRegisterFetchPlanResolverHolderWhenNoEntityManagerFactoryBean() {

        runner.run(context -> assertThat(context).doesNotHaveBean(FetchPlanResolverHolder.class));
    }

    @Test
    void shouldStartWithNoJpaClassOnTheClasspath() {

        runner.withClassLoader(new FilteredClassLoader(EntityManagerFactory.class, FetchPlanResolverHolder.class))
            .run(context -> assertThat(context).hasNotFailed()
                .hasSingleBean(CursorEncoder.class)
                .hasSingleBean(WebMvcConfigurer.class));
    }

    @Test
    void shouldNeverRegisterAggregateExecutorHolderRegardlessOfEntityManagerFactory() {

        runner.run(context -> assertThat(context).doesNotHaveBean(AggregateExecutorHolder.class));
        runner.withUserConfiguration(EntityManagerFactoryConfig.class)
            .run(context -> assertThat(context).doesNotHaveBean(AggregateExecutorHolder.class));
    }

    @Test
    void shouldRegisterFetchPlanResolverHolderWhenEntityManagerFactoryBeanPresent() {

        runner.withUserConfiguration(EntityManagerFactoryConfig.class)
            .run(context -> assertThat(context).hasSingleBean(FetchPlanResolverHolder.class));
    }

    @Test
    void shouldBackOffFetchPlanResolverHolderWhenUserBeanPresent() {

        runner.withUserConfiguration(EntityManagerFactoryConfig.class, UserFetchPlanResolverConfig.class)
            .run(context -> assertThat(context).hasSingleBean(FetchPlanResolverHolder.class)
                .getBean(FetchPlanResolverHolder.class)
                .isSameAs(context.getBean("userFetchPlanResolver")));
    }

    /** Supplies a stub {@link EntityManagerFactory} for the conditional-on-bean tests. */
    @Configuration
    static class EntityManagerFactoryConfig {

        @Bean
        EntityManagerFactory entityManagerFactory() {

            return mock(EntityManagerFactory.class);
        }
    }

    /** Supplies a user {@link CursorEncoder} that should back off the default bean. */
    @Configuration
    static class UserCursorEncoderConfig {

        @Bean
        CursorEncoder cursorEncoder() {

            return mock(CursorEncoder.class);
        }
    }

    /** Supplies a user {@link FetchPlanResolverHolder} bean to verify the back-off path. */
    @Configuration
    static class UserFetchPlanResolverConfig {

        @Bean
        FetchPlanResolverHolder userFetchPlanResolver(final EntityManagerFactory entityManagerFactory) {

            return new FetchPlanResolverHolder(entityManagerFactory);
        }
    }
}
