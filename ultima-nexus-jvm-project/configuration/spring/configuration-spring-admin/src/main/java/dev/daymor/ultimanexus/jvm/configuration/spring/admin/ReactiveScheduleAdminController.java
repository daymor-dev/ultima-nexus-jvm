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

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Lists the schedules and runs one now, on the reactive stack.
 *
 * <p>
 * The same routes, statuses and bodies as {@link ScheduleAdminController}. The run is awaited without holding a
 * thread.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/admin/schedules
 * // -> 200 [{"name":"nightly-expiry","kind":"CRON","enabled":true,"cadence":"0 0 2 * * *","lastRun":null}]
 * }
 *
 * @author Malcolm Rozé
 * @see    AdminProperties
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.admin.path:/admin}/schedules")
public class ReactiveScheduleAdminController {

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
    public ReactiveScheduleAdminController(final ScheduleAdmin scheduleAdmin, final AdminProperties properties) {

        this.admin = scheduleAdmin;
        this.authority = Objects.requireNonNull(properties.schedules().authority(), "schedules role");
    }

    /**
     * Lists the registered schedules with their last run.
     *
     * @return the schedules, 401 or 403.
     */
    @GetMapping
    public Mono<ResponseEntity<Object>> schedules() {

        return ReactiveAdminDecisions.of(authority).map(decision -> {

            if (decision != AdminDecision.ALLOWED) {

                return AdminResponses.refused(decision);
            }
            return ResponseEntity.ok((Object) admin.list());
        });
    }

    /**
     * Runs one schedule now.
     *
     * @param  name the schedule name.
     * @return      the run, or the refusal.
     */
    @PostMapping("/{name}/run")
    public Mono<ResponseEntity<Object>> run(@PathVariable final String name) {

        return ReactiveAdminDecisions.of(authority).flatMap(decision -> {

            if (decision != AdminDecision.ALLOWED) {

                return Mono.just(AdminResponses.refused(decision));
            }
            return Mono.fromCompletionStage(() -> admin.run(name)).map(AdminResponses::of);
        });
    }

    /**
     * Starts one schedule now and answers at once, without waiting for the run.
     *
     * @param  name the schedule name.
     * @return      {@code 202} with the run to follow, or the refusal.
     */
    @PostMapping("/{name}/runs")
    public Mono<ResponseEntity<Object>> start(@PathVariable final String name) {

        return ReactiveAdminDecisions.of(authority).map(decision -> {

            if (decision != AdminDecision.ALLOWED) {

                return AdminResponses.refused(decision);
            }
            return AdminResponses.of(admin.start(name));
        });
    }

    /**
     * Answers where a run stands.
     *
     * @param  name  the schedule name.
     * @param  runId the run identifier an earlier answer carried.
     * @return       {@code 200} with the report, 400, 401, 403 or 404.
     */
    @GetMapping("/{name}/runs/{runId}")
    public Mono<ResponseEntity<Object>> progress(@PathVariable final String name, @PathVariable final String runId) {

        return ReactiveAdminDecisions.of(authority).map(decision -> {

            if (decision != AdminDecision.ALLOWED) {

                return AdminResponses.refused(decision);
            }
            return admin.progress(name, runId);
        });
    }
}
