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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.Set;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GroupedOpenApiEmitter} verifying short-circuit
 * behaviour on fewer than two versions and the URL-versioning
 * convention for {@code pathsToMatch}.
 *
 * <p>
 * Convention:
 * </p>
 * <ul>
 * <li>version 1 → {@code /**} (un-prefixed)</li>
 * <li>version {@code N > 1} → {@code /vN/**}</li>
 * </ul>
 *
 * <p>
 * Regresses if a refactor ever changes the prefix invariant, which
 * would silently break the existing un-versioned controller shape.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GroupedOpenApiEmitterTest {

    /** Target package for the generated configuration class. */
    private static final String PACKAGE_NAME = "com.example";

    /** Processor canonical name stamped into {@code @Generated}. */
    private static final String PROCESSOR_NAME
        = "dev.daymor.ultimanexus.jvm.processor.java.spring.application.ApplicationProcessor";

    /** Path glob expected for version 1 (un-prefixed URL space). */
    private static final String PATH_V1 = "\"/**\"";

    /** Path glob expected for version 2. */
    private static final String PATH_V2 = "\"/v2/**\"";

    /** Path glob expected for version 3. */
    private static final String PATH_V3 = "\"/v3/**\"";

    @Test
    void shouldReturnNullWhenNoVersionsDeclared() {

        assertThat(GroupedOpenApiEmitter.emit(PACKAGE_NAME, PROCESSOR_NAME, Set.of())).isNull();
    }

    @Test
    void shouldReturnNullWhenOnlyOneVersionDeclared() {

        assertThat(GroupedOpenApiEmitter.emit(PACKAGE_NAME, PROCESSOR_NAME, Set.of(1))).isNull();
    }

    @Test
    void shouldEmitConfigurationWhenTwoOrMoreVersionsDeclared() {

        final JavaFile file = GroupedOpenApiEmitter.emit(PACKAGE_NAME, PROCESSOR_NAME, Set.of(1, 2));

        assertThat(file).isNotNull();
        final String source = file.toString();
        assertThat(source).contains("class GroupedOpenApiConfig").contains("@Configuration").contains("@Bean");
    }

    @Test
    void shouldEmitUnprefixedPathForVersionOne() {

        final JavaFile file = GroupedOpenApiEmitter.emit(PACKAGE_NAME, PROCESSOR_NAME, Set.of(1, 2));

        assertThat(file).isNotNull();
        assertThat(file.toString()).contains(PATH_V1);
    }

    @Test
    void shouldEmitPrefixedPathForVersionsGreaterThanOne() {

        final JavaFile file = GroupedOpenApiEmitter.emit(PACKAGE_NAME, PROCESSOR_NAME, Set.of(1, 2, 3));

        assertThat(file).isNotNull();
        final String source = file.toString();
        assertThat(source).contains(PATH_V2).contains(PATH_V3);
    }

    @Test
    void shouldEmitGroupNamePerVersion() {

        final JavaFile file = GroupedOpenApiEmitter.emit(PACKAGE_NAME, PROCESSOR_NAME, Set.of(1, 2));

        assertThat(file).isNotNull();
        final String source = file.toString();
        assertThat(source).contains(".group(\"v1\")").contains(".group(\"v2\")");
    }
}
