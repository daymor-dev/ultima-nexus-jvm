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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link TenantScheduledTasks}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantScheduledTasksTest {

    /** The schedule the refused task is registered under. */
    private static final String SCHEDULE = "invitation-expiry";

    @Test
    void shouldRefuseEveryPerTenantTaskNamingTheScheduleWhenTheTenancyRuntimeIsAbsent() {

        // Arrange
        final TenantScheduledTasks tasks = TenantScheduledTasks.unavailable();

        // Act and Assert
        assertThatThrownBy(() -> tasks.perTenant(SCHEDULE, () -> {

            // never registered
        })).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(SCHEDULE)
            .hasMessageContaining("ultima-nexus.tenancy.enabled=true")
            .hasMessageContaining("TenantDirectory");
    }
}
