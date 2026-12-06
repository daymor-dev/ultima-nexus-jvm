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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitWindowTest {

    @Test
    void shouldResolveSingularAndPluralAndAbbreviatedTokens() {

        assertThat(RateLimitWindow.fromToken("second")).isEqualTo(RateLimitWindow.SECOND);
        assertThat(RateLimitWindow.fromToken("seconds")).isEqualTo(RateLimitWindow.SECOND);
        assertThat(RateLimitWindow.fromToken("MINUTE")).isEqualTo(RateLimitWindow.MINUTE);
        assertThat(RateLimitWindow.fromToken(" Hours ")).isEqualTo(RateLimitWindow.HOUR);
        assertThat(RateLimitWindow.fromToken("d")).isEqualTo(RateLimitWindow.DAY);
    }

    @Test
    void shouldReturnNullWhenTokenIsUnknownOrNull() {

        assertThat(RateLimitWindow.fromToken("week")).isNull();
        assertThat(RateLimitWindow.fromToken(null)).isNull();
    }

    @Test
    void shouldExposeWindowDuration() {

        assertThat(RateLimitWindow.SECOND.duration()).isEqualTo(Duration.ofSeconds(1));
        assertThat(RateLimitWindow.DAY.duration()).isEqualTo(Duration.ofDays(1));
    }
}
