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

package dev.daymor.ultimanexus.jvm.annotation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BulkSafety} verifying enum constants
 * and value completeness.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkSafetyTest {

    @Test
    void shouldContainAllExpectedLevelsInOrder() {

        assertThat(BulkSafety.values()).containsExactly(BulkSafety.INHERIT, BulkSafety.OFF, BulkSafety.WARN,
            BulkSafety.ENFORCE);
    }

    @Test
    void shouldResolveEveryConstantFromItsName() {

        for (final BulkSafety level: BulkSafety.values()) {

            assertThat(BulkSafety.valueOf(level.name())).isEqualTo(level);
        }
    }
}
