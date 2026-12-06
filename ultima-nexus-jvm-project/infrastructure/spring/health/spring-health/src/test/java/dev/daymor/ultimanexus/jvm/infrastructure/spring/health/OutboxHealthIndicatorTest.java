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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.health;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests for {@link OutboxHealthIndicator}, driven through a mocked
 * {@link JdbcTemplate} answering the backlog count query.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class OutboxHealthIndicatorTest {

    /** Backlog at which the indicator flips to DOWN. */
    private static final long THRESHOLD = 100L;

    /** Backlog below the threshold. */
    private static final long HEALTHY_BACKLOG = 5L;

    /** Backlog at the threshold. */
    private static final long STALLED_BACKLOG = 100L;

    /** Health detail key carrying the backlog depth. */
    private static final String BACKLOG_KEY = "backlog";

    /** Mocked JDBC template returning the backlog count. */
    @Mock
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldReportUpWhenBacklogBelowThreshold() {

        given(this.jdbcTemplate.queryForObject(anyString(), eq(Long.class))).willReturn(HEALTHY_BACKLOG);
        final OutboxHealthIndicator indicator = new OutboxHealthIndicator(this.jdbcTemplate, THRESHOLD);

        final Health health = indicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry(BACKLOG_KEY, HEALTHY_BACKLOG)
            .containsEntry("threshold", THRESHOLD);
    }

    @Test
    void shouldReportDownWhenBacklogReachesThreshold() {

        given(this.jdbcTemplate.queryForObject(anyString(), eq(Long.class))).willReturn(STALLED_BACKLOG);
        final OutboxHealthIndicator indicator = new OutboxHealthIndicator(this.jdbcTemplate, THRESHOLD);

        final Health health = indicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsEntry(BACKLOG_KEY, STALLED_BACKLOG);
    }

    @Test
    void shouldReportZeroBacklogWhenQueryReturnsNull() {

        given(this.jdbcTemplate.queryForObject(anyString(), eq(Long.class))).willReturn(null);
        final OutboxHealthIndicator indicator = new OutboxHealthIndicator(this.jdbcTemplate, THRESHOLD);

        final Health health = indicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry(BACKLOG_KEY, 0L);
    }
}
