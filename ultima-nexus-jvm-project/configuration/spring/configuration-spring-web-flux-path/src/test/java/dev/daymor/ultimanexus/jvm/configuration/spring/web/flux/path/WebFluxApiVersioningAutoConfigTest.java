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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.flux.path;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.configuration.spring.web.path.ApiVersioningProperties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WebFluxApiVersioningAutoConfig}: the dotted wrapped key binds and
 * registers the configurer.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebFluxApiVersioningAutoConfigTest {

    /** The runner with the auto-configuration under test. */
    private final ReactiveWebApplicationContextRunner runner = new ReactiveWebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(WebFluxApiVersioningAutoConfig.class));

    @Test
    void shouldRegisterConfigurerWhenDottedMediaTypeKeyIsSet() {

        runner
            .withPropertyValues("ultima-nexus.api-versioning.use.media-type=application/vnd.application+json",
                "ultima-nexus.api-versioning.supported=2")
            .run(context -> assertThat(context).hasNotFailed().hasSingleBean(ApiVersioningWebFluxConfigurer.class));
    }

    @Test
    void shouldBackOffWhenApplicationDefinesItsOwnConfigurer() {

        runner
            .withBean(ApiVersioningWebFluxConfigurer.class,
                () -> new ApiVersioningWebFluxConfigurer(new ApiVersioningProperties(
                    new ApiVersioningProperties.Use(null, null, null, null, "version"), List.of(), null, null, null)))
            .run(context -> assertThat(context).hasSingleBean(ApiVersioningWebFluxConfigurer.class));
    }
}
