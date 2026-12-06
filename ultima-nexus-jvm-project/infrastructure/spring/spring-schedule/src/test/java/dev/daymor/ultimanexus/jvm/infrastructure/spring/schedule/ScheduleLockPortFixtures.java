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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.schedule;

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleLockPort;

/**
 * Lock ports shared by the scheduling tests.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ScheduleLockPortFixtures {

    private ScheduleLockPortFixtures() {

        // Not instantiable
    }

    /**
     * Returns a port granting every request, as a single-node application does.
     *
     * @return the granting port.
     */
    static ScheduleLockPort ownEverything() {

        return definition -> Optional.of(() -> {

            // A single instance owns every run outright, so there is nothing to release.
        });
    }
}
