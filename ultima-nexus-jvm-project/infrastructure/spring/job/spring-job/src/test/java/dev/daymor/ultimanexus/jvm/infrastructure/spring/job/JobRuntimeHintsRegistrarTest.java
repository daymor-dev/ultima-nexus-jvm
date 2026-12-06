/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies {@link JobRuntimeHintsRegistrar} registers the schema script every
 * store backend loads by a {@code classpath:} location.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JobRuntimeHintsRegistrarTest {

    /** Fresh hints container exercised per test. */
    private final RuntimeHints hints = new RuntimeHints();

    @Test
    void shouldRegisterTheSchemaScriptWhenInvoked() {

        new JobRuntimeHintsRegistrar().registerHints(hints, Thread.currentThread().getContextClassLoader());

        assertThat(RuntimeHintsPredicates.resource().forResource(JobSchemaScript.RESOURCE)).accepts(hints);
    }

    @Test
    void shouldNameScriptPresentOnTheClasspathWhenRegistering() {

        assertThat(new ClassPathResource(JobSchemaScript.RESOURCE).exists()).isTrue();
    }
}
