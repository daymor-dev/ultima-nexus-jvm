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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStatsPort;

/**
 * Shows the background jobs by state, on the reactive stack.
 *
 * <p>
 * The same route, statuses and body as {@link JobAdminController}.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/admin/jobs
 * // -> 200 {"counts":{"PENDING":0,"RUNNING":0,"SUCCEEDED":3,"FAILED":0,"CANCELLED":0}}
 * }
 *
 * @author Malcolm Rozé
 * @see    AdminProperties
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.admin.path:/admin}/jobs")
public class ReactiveJobAdminController {

    /** Reports what could not be read. */
    private static final Logger LOG = LoggerFactory.getLogger(ReactiveJobAdminController.class);

    /** The statistics. */
    private final ReactiveJobStatsPort stats;

    /** The authority a caller needs. */
    private final String authority;

    /**
     * Creates the controller.
     *
     * @param jobStats   the statistics.
     * @param properties the settings, whose jobs group names the role.
     */
    public ReactiveJobAdminController(final ReactiveJobStatsPort jobStats, final AdminProperties properties) {

        this.stats = jobStats;
        this.authority = Objects.requireNonNull(properties.jobs().authority(), "jobs role");
    }

    /**
     * Shows the job counts.
     *
     * @return the counts, 401, 403 or 503.
     */
    @GetMapping
    public Mono<ResponseEntity<Object>> jobs() {

        return ReactiveAdminDecisions.of(authority).flatMap(decision -> {

            if (decision != AdminDecision.ALLOWED) {

                return Mono.just(AdminResponses.refused(decision));
            }
            return Mono.from(JdkFlowAdapter.flowPublisherToFlux(stats.countByState()))
                .map(JobResponses::of)
                .onErrorResume(failure -> {

                    LOG.warn("The job counts could not be read.", failure);
                    return Mono
                        .just(AdminResponses.error(HttpStatus.SERVICE_UNAVAILABLE, AdminError.jobsUnavailable()));
                });
        });
    }
}
