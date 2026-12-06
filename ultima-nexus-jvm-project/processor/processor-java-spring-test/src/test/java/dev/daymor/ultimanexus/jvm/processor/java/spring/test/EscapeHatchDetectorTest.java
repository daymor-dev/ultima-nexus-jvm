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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the language-neutral hand-written-test probe.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EscapeHatchDetectorTest {

    /** The package the probed test class lives in. */
    private static final String PACKAGE = "com.example";

    /** The simple name of the probed test class. */
    private static final String CLASS_NAME = "CompanyFT";

    @Test
    void shouldReportExistsWhenTheClassIsVisible() {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder().withType(existingTestClass()).build();

        final boolean exists = EscapeHatchDetector.exists(PACKAGE, CLASS_NAME, environment);

        assertThat(exists).isTrue();
    }

    @Test
    void shouldReportAbsentWhenNoSuchClassIsVisible() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean exists = EscapeHatchDetector.exists(PACKAGE, CLASS_NAME, environment);

        assertThat(exists).isFalse();
    }

    @Test
    void shouldProbeTheUnqualifiedNameWhenThePackageIsEmpty() {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(CLASS_NAME, SourceShape.CONCRETE_CLASS, List.of(), List.of()))
            .build();

        final boolean exists = EscapeHatchDetector.exists("", CLASS_NAME, environment);

        assertThat(exists).isTrue();
    }

    private static FakeSourceType existingTestClass() {

        return FakeSourceType.of(PACKAGE + "." + CLASS_NAME, SourceShape.CONCRETE_CLASS, List.of(), List.of());
    }
}
