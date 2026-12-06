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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import java.util.Map;
import java.util.Optional;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests for {@link ApplicationClassOption}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApplicationClassOptionTest {

    /** The simple name of the main class. */
    private static final String MAIN = "SampleApplication";

    @Test
    void shouldBeEmptyWhenTheOptionIsAbsent() {

        assertThat(ApplicationClassOption.from(Map.of())).isEmpty();
    }

    @Test
    void shouldBeEmptyWhenTheOptionIsBlank() {

        assertThat(ApplicationClassOption.from(Map.of(ApplicationClassOption.OPTION, "  "))).isEmpty();
    }

    @Test
    void shouldSplitPackageAndSimpleName() {

        final Optional<ClassName> main
            = ApplicationClassOption.from(Map.of(ApplicationClassOption.OPTION, " dev.daymor.sample." + MAIN + " "));

        assertThat(main).hasValueSatisfying(name -> {

            assertThat(name.packageName()).isEqualTo("dev.daymor.sample");
            assertThat(name.simpleName()).isEqualTo(MAIN);
        });
    }

    @Test
    void shouldRejectClassInTheDefaultPackage() {

        assertThatIllegalArgumentException()
            .isThrownBy(() -> ApplicationClassOption.from(Map.of(ApplicationClassOption.OPTION, MAIN)))
            .withMessageContaining(ApplicationClassOption.OPTION);
    }

    @Test
    void shouldRejectAnInvalidJavaName() {

        assertThatIllegalArgumentException()
            .isThrownBy(() -> ApplicationClassOption.from(Map.of(ApplicationClassOption.OPTION, "com.example.class")));
        assertThatIllegalArgumentException()
            .isThrownBy(() -> ApplicationClassOption.from(Map.of(ApplicationClassOption.OPTION, "com..Bad")));
    }
}
