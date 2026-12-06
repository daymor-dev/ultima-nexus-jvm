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

package dev.daymor.ultimanexus.jvm.example.spring.workflow.schedule;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Action;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Schedule;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Session entity showcasing clock-driven use cases in isolation.
 *
 * <p>
 * {@link Schedule} binds a business action to the clock: the framework
 * generates a registrar that fires the action's use case on the declared
 * cadence, so the same method serves both the periodic run and the
 * on-demand endpoint — with nothing else in the app to distract from the
 * feature.
 * </p>
 *
 * <p>
 * A cadence declared here is a default: naming the schedule lets an
 * operator retune it per environment under
 * {@code ultima-nexus.schedule.<name>.*} without touching the code.
 * </p>
 *
 * {@snippet :
 *
 * StaleSession session = new StaleSession(null, "web-42", false);
 * }
 *
 * @param  id      The unique identifier.
 * @param  token   The session token.
 * @param  expired Whether the session has been expired by a scheduled run.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Queryable(filterable = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record StaleSession(@Nullable UUID id, String token, boolean expired) {

    /**
     * Expires the session — a bulk action applied across every matching
     * row, fired nightly by the generated registrar and also reachable as
     * {@code POST /stale-sessions/expire}.
     *
     * <p>
     * A bulk action is schedulable because it runs over the whole set: a
     * scheduled run carries no request, so it has no single entity to act
     * on.
     * </p>
     *
     * @return A session marked expired.
     */
    @Action(bulk = true)
    @Schedule(name = "nightly-expiry", cron = "0 0 2 * * *", zone = "UTC")
    public StaleSession expire() {

        return new StaleSession(id, token, true);
    }
}
