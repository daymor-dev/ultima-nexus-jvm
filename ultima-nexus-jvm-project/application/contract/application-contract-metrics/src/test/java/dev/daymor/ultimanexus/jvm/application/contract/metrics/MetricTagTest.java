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

package dev.daymor.ultimanexus.jvm.application.contract.metrics;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link MetricTag}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MetricTagTest {

    /** Sample dimension name. */
    private static final String KEY = "entity";

    /** Sample dimension value. */
    private static final String VALUE = "company";

    @Test
    void shouldExposeBothComponentsWhenConstructed() {

        final MetricTag tag = MetricTag.of(KEY, VALUE);

        assertThat(tag.key()).as("tag key").isEqualTo(KEY);
        assertThat(tag.value()).as("tag value").isEqualTo(VALUE);
    }

    @Test
    void shouldRejectNullKeyWhenConstructed() {

        assertThatThrownBy(() -> MetricTag.of(null, VALUE)).as("null key rejected")
            .isInstanceOf(NullPointerException.class)
            .hasMessage("key");
    }

    @Test
    void shouldRejectNullValueWhenConstructed() {

        assertThatThrownBy(() -> MetricTag.of(KEY, null)).as("null value rejected")
            .isInstanceOf(NullPointerException.class)
            .hasMessage("value");
    }

    @Test
    void shouldRejectBlankKeyWhenConstructed() {

        assertThatThrownBy(() -> MetricTag.of("  ", VALUE)).as("blank key rejected")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("must not be blank");
    }
}
