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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.path;

import java.util.function.Predicate;

import org.junit.jupiter.api.Test;
import org.springframework.fixture.apiprefix.InfrastructureRestControllerFixture;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;

import dev.daymor.ultimanexus.jvm.infrastructure.fixture.apiprefix.FrameworkInfraRestControllerFixture;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ApiPrefixWebMvcConfigurer} controller selection and the
 * empty-prefix short-circuit.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApiPrefixWebMvcConfigurerTest {

    @Test
    void shouldSelectApplicationRestControllerForPrefixing() {

        assertThat(ApiPrefixWebMvcConfigurer.isApplicationRestController(ApplicationApiController.class)).isTrue();
    }

    @Test
    void shouldNotSelectPlainControllerForPrefixing() {

        assertThat(ApiPrefixWebMvcConfigurer.isApplicationRestController(FrontendViewController.class)).isFalse();
    }

    @Test
    void shouldNotSelectInfrastructureRestControllerForPrefixing() {

        assertThat(ApiPrefixWebMvcConfigurer.isApplicationRestController(InfrastructureRestControllerFixture.class))
            .isFalse();
    }

    @Test
    void shouldNotSelectFrameworkInfrastructureRestControllerForPrefixing() {

        assertThat(ApiPrefixWebMvcConfigurer.isApplicationRestController(FrameworkInfraRestControllerFixture.class))
            .isFalse();
    }

    @Test
    void shouldNotApplyPrefixWhenApiPrefixIsEmpty() {

        final RecordingPathMatchConfigurer configurer = new RecordingPathMatchConfigurer();

        new ApiPrefixWebMvcConfigurer("").configurePathMatch(configurer);

        assertThat(configurer.prefixApplied).isFalse();
    }

    @Test
    void shouldApplyPrefixWhenApiPrefixIsSet() {

        final RecordingPathMatchConfigurer configurer = new RecordingPathMatchConfigurer();

        new ApiPrefixWebMvcConfigurer("/api").configurePathMatch(configurer);

        assertThat(configurer.prefixApplied).isTrue();
    }

    /** A representative application REST controller in the application's own package. */
    @RestController
    private static final class ApplicationApiController {}

    /** A representative frontend view controller — a plain stereotype controller. */
    @Controller
    private static final class FrontendViewController {}

    /** Records whether a path prefix was applied, to assert the empty-prefix short-circuit. */
    private static final class RecordingPathMatchConfigurer extends PathMatchConfigurer {

        /** Whether {@link #addPathPrefix} was invoked. */
        private boolean prefixApplied;

        @Override
        public PathMatchConfigurer addPathPrefix(final String prefix, final Predicate<Class<?>> predicate) {

            this.prefixApplied = true;
            return super.addPathPrefix(prefix, predicate);
        }
    }
}
