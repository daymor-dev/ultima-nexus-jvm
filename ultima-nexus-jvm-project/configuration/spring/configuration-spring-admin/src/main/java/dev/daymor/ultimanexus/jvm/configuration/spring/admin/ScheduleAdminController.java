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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lists the schedules and runs one now, on the blocking stack.
 *
 * <p>
 * <strong>What each status means.</strong> {@code 200} with the schedules, or with the finished run; {@code 202}
 * when a run outlasts the configured wait (it goes on, and a second request is answered {@code 409} until it
 * ends); {@code 400} for a name that is not acceptable; {@code 401} without a signed-in caller; {@code 403} to a
 * caller without the configured role; {@code 404} for a name no schedule has; {@code 409} while the schedule is
 * running or another instance owns it. Every refusal carries a typed {@link AdminError} body.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/admin/schedules/nightly-expiry/run
 * // -> 200 {"outcome":"SUCCEEDED","startedAt":"2026-10-31T02:00:00Z","durationMillis":412}
 * }
 *
 * @author Malcolm Rozé
 * @see    AdminProperties
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.admin.path:/admin}/schedules")
public class ScheduleAdminController {

    /** The schedules. */
    private final ScheduleAdmin admin;

    /** The authority a caller needs. */
    private final String authority;

    /**
     * Creates the controller.
     *
     * @param scheduleAdmin the schedules.
     * @param properties    the settings, whose schedules group names the role.
     */
    public ScheduleAdminController(final ScheduleAdmin scheduleAdmin, final AdminProperties properties) {

        this.admin = scheduleAdmin;
        this.authority = Objects.requireNonNull(properties.schedules().authority(), "schedules role");
    }

    /**
     * Lists the registered schedules with their last run.
     *
     * @return the schedules, 401 or 403.
     */
    @GetMapping
    public ResponseEntity<Object> schedules() {

        final AdminDecision decision
            = AdminDecision.of(SecurityContextHolder.getContext().getAuthentication(), authority);

        if (decision != AdminDecision.ALLOWED) {

            return AdminResponses.refused(decision);
        }
        return ResponseEntity.ok(admin.list());
    }

    /**
     * Runs one schedule now.
     *
     * @param  name the schedule name.
     * @return      the run, or the refusal.
     */
    @PostMapping("/{name}/run")
    public CompletionStage<ResponseEntity<Object>> run(@PathVariable final String name) {

        final AdminDecision decision
            = AdminDecision.of(SecurityContextHolder.getContext().getAuthentication(), authority);

        if (decision != AdminDecision.ALLOWED) {

            return CompletableFuture.completedFuture(AdminResponses.refused(decision));
        }
        return admin.run(name).thenApply(AdminResponses::of);
    }

    /**
     * Starts one schedule now and answers at once, without waiting for the run.
     *
     * @param  name the schedule name.
     * @return      {@code 202} with the run to follow, or the refusal.
     */
    @PostMapping("/{name}/runs")
    public ResponseEntity<Object> start(@PathVariable final String name) {

        final AdminDecision decision
            = AdminDecision.of(SecurityContextHolder.getContext().getAuthentication(), authority);

        if (decision != AdminDecision.ALLOWED) {

            return AdminResponses.refused(decision);
        }
        return AdminResponses.of(admin.start(name));
    }

    /**
     * Answers where a run stands.
     *
     * @param  name  the schedule name.
     * @param  runId the run identifier an earlier answer carried.
     * @return       {@code 200} with the report, 400, 401, 403 or 404.
     */
    @GetMapping("/{name}/runs/{runId}")
    public ResponseEntity<Object> progress(@PathVariable final String name, @PathVariable final String runId) {

        final AdminDecision decision
            = AdminDecision.of(SecurityContextHolder.getContext().getAuthentication(), authority);

        if (decision != AdminDecision.ALLOWED) {

            return AdminResponses.refused(decision);
        }
        return admin.progress(name, runId);
    }
}
