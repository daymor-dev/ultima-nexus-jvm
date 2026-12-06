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

package dev.daymor.ultimanexus.jvm.test.performance.spring;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the Spring profiles {@link AbstractSpringEndpointBenchmark}
 * boots the application under.
 *
 * <p>
 * A benchmark starts the application through {@code SpringApplication}, which
 * never reads {@code @ActiveProfiles}; the base reads it instead, so a
 * benchmark runs under the profiles its class declares.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BenchmarkActiveProfilesTest {

    /** A profile a benchmark class declares. */
    private static final String DECLARED_PROFILE = "bench";

    @Test
    void shouldBootUnderDeclaredProfilesWhenClassDeclaresActiveProfiles() {

        assertThat(AbstractSpringEndpointBenchmark.activeProfilesOf(DeclaredBenchmark.class))
            .containsExactly(DECLARED_PROFILE);
    }

    @Test
    void shouldBootUnderDeclaredProfilesWhenSubclassInheritsActiveProfiles() {

        assertThat(AbstractSpringEndpointBenchmark.activeProfilesOf(GeneratedHarness.class))
            .as("JMH runs a generated subclass of the declaring benchmark")
            .containsExactly(DECLARED_PROFILE);
    }

    @Test
    void shouldBootUnderTestProfileWhenClassDeclaresNone() {

        assertThat(AbstractSpringEndpointBenchmark.activeProfilesOf(UndeclaredBenchmark.class)).containsExactly("test");
    }

    @Test
    void shouldBootUnderNoProfileWhenClassDeclaresEmptyActiveProfiles() {

        assertThat(AbstractSpringEndpointBenchmark.activeProfilesOf(EmptyBenchmark.class)).isEmpty();
    }

    /** A benchmark class naming one profile. */
    @ActiveProfiles(DECLARED_PROFILE)
    private static class DeclaredBenchmark {

        // Carries the annotation only
    }

    /** Stands in for the subclass JMH generates. */
    private static final class GeneratedHarness extends DeclaredBenchmark {

        // Inherits the annotation only
    }

    /** A benchmark class declaring no profile. */
    private static final class UndeclaredBenchmark {

        // Declares nothing
    }

    /** A benchmark class opting out of every profile. */
    @ActiveProfiles({})
    private static final class EmptyBenchmark {

        // Carries the annotation only
    }
}
