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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobStatsPort;

/**
 * Shows the background jobs by state, on the blocking stack.
 *
 * <p>
 * {@code 200} with a count for every state ({@code PENDING}, {@code RUNNING}, {@code SUCCEEDED}, {@code FAILED},
 * {@code CANCELLED}); {@code 401} without a signed-in caller; {@code 403} without the configured role;
 * {@code 503} with a typed body when the store cannot be read. Payloads, keys and errors of single jobs are never
 * returned.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/admin/jobs
 * // -> 200 {"counts":{"PENDING":2,"RUNNING":1,"SUCCEEDED":40,"FAILED":0,"CANCELLED":0}}
 * }
 *
 * @author Malcolm Rozé
 * @see    AdminProperties
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.admin.path:/admin}/jobs")
public class JobAdminController {

    /** Reports what could not be read. */
    private static final Logger LOG = LoggerFactory.getLogger(JobAdminController.class);

    /** The statistics. */
    private final JobStatsPort stats;

    /** The authority a caller needs. */
    private final String authority;

    /**
     * Creates the controller.
     *
     * @param jobStats   the statistics.
     * @param properties the settings, whose jobs group names the role.
     */
    public JobAdminController(final JobStatsPort jobStats, final AdminProperties properties) {

        this.stats = jobStats;
        this.authority = Objects.requireNonNull(properties.jobs().authority(), "jobs role");
    }

    /**
     * Shows the job counts.
     *
     * @return the counts, 401, 403 or 503.
     */
    @GetMapping
    public ResponseEntity<Object> jobs() {

        final AdminDecision decision
            = AdminDecision.of(SecurityContextHolder.getContext().getAuthentication(), authority);

        if (decision != AdminDecision.ALLOWED) {

            return AdminResponses.refused(decision);
        }

        // Reading inside a future turns any failure of the store into a failed stage, handled in one place.
        return CompletableFuture.supplyAsync(stats::countByState, Runnable::run).handle((counts, failure) -> {

            if (failure != null) {

                LOG.warn("The job counts could not be read.", failure);
                return AdminResponses.error(HttpStatus.SERVICE_UNAVAILABLE, AdminError.jobsUnavailable());
            }
            return JobResponses.of(counts);
        }).join();
    }
}
