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

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.config.WebFluxConfigurer;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Base64CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactivePaginationAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactivePaginationAutoConfigTest {

    /** A reactive web context — the only stack this configuration applies to. */
    private final ReactiveWebApplicationContextRunner reactiveRunner = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ReactivePaginationAutoConfig.class));

    @Test
    void shouldRegisterTheResolverConfigurerOnTheReactiveStack() {

        reactiveRunner.run(context -> assertThat(context).hasSingleBean(WebFluxConfigurer.class));
    }

    @Test
    void shouldRegisterTheDefaultCursorEncoderWhenTheApplicationSuppliesNone() {

        reactiveRunner.run(context -> assertThat(context).hasSingleBean(CursorEncoder.class)
            .getBean(CursorEncoder.class)
            .isInstanceOf(Base64CursorEncoder.class));
    }

    @Test
    void shouldBackOffTheCursorEncoderWhenTheApplicationSuppliesItsOwn() {

        reactiveRunner.withUserConfiguration(CustomEncoderConfig.class)
            .run(
                context -> assertThat(context).getBean(CursorEncoder.class).isNotInstanceOf(Base64CursorEncoder.class));
    }

    @Test
    void shouldBackOffEntirelyWhenTheStackIsNotReactive() {

        // A plain (non-web) context must see nothing from this configuration — that is what keeps a
        // servlet application from picking up a WebFlux configurer it cannot use.
        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ReactivePaginationAutoConfig.class))
            .run(context -> assertThat(context).doesNotHaveBean(WebFluxConfigurer.class));
    }

    /** Supplies an application-owned cursor encoder, so the default must back off. */
    @Configuration(proxyBeanMethods = false)
    static class CustomEncoderConfig {

        @Bean
        CursorEncoder customCursorEncoder() {

            return new CursorEncoder() {

                @Override
                public String encode(final PageRequest.Cursor cursor) {

                    return "custom";
                }

                @Override
                public PageRequest.Cursor decode(final String token) {

                    throw new UnsupportedOperationException("never decoded in this test");
                }
            };
        }
    }
}
