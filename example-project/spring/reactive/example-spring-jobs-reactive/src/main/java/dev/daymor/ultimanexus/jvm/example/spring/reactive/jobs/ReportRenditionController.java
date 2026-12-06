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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.jobs;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Lets a client ask for a report's rendition and see where each one stands.
 *
 * <p>
 * Hand-written because a job's status belongs to the resource it is about:
 * this controller sits under the report's own path, so whatever rules secure
 * the report secure its renditions too, and it decides what a client sees of
 * a job. Asking answers {@code 202 Accepted} at once — the rendering happens
 * later, on the worker — and a retry or a cancellation only reaches jobs of
 * the report in the path.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/reports/{reportId}/renditions?instruction=render -> 202, the recorded job
 * // GET /api/reports/{reportId}/renditions -> the report's jobs, newest first
 * // POST /api/reports/{reportId}/renditions/{jobId}/retry -> 200, or 409 when it has not failed
 * // DELETE /api/reports/{reportId}/renditions/{jobId} -> 200, or 409 when it has started
 * }
 *
 * @author Malcolm Rozé
 * @see    ReportRenderer
 * @since  0.9.0
 */
// Mapped without the API prefix: the framework's WebFlux configurer prepends it to every application REST
// controller.
@RestController
@RequestMapping("/reports/{reportId}/renditions")
public final class ReportRenditionController {

    /** The path segment naming one job. */
    private static final String JOB_PATH = "/{jobId}";

    /** The queue renditions are enqueued in and read from. */
    private final ReactiveJobQueuePort jobQueue;

    /**
     * Creates the controller.
     *
     * @param jobQueue the queue renditions are enqueued in and read from.
     */
    public ReportRenditionController(final ReactiveJobQueuePort jobQueue) {

        this.jobQueue = jobQueue;
    }

    /**
     * Asks for a rendition of a report.
     *
     * @param  reportId    the report.
     * @param  instruction how to render it.
     * @return             the recorded job.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Mono<Map<String, Object>> render(
        @PathVariable final UUID reportId,
        @RequestParam(defaultValue = ReportRenderer.RENDER) final String instruction) {

        return ReactorFlow
            .toMono(jobQueue.enqueue(JobRequest.of(ReportRenderer.KIND, reportId.toString(), instruction)))
            .map(ReportRenditionController::statusOf);
    }

    /**
     * Lists a report's renditions.
     *
     * @param  reportId the report.
     * @return          its renditions, newest first.
     */
    @GetMapping
    public Flux<Map<String, Object>> renditions(@PathVariable final UUID reportId) {

        return ReactorFlow.toFlux(jobQueue.jobs(ReportRenderer.KIND, reportId.toString()))
            .map(ReportRenditionController::statusOf);
    }

    /**
     * Gives a failed rendition a fresh set of attempts.
     *
     * @param  reportId the report.
     * @param  jobId    the rendition's job.
     * @return          the requeued job, or {@code 409} when it has not failed.
     */
    @PostMapping(JOB_PATH + "/retry")
    public Mono<ResponseEntity<Map<String, Object>>> retry(
        @PathVariable final UUID reportId, @PathVariable final String jobId) {

        return ownJob(reportId, jobId).flatMap(job -> ReactorFlow.toMono(jobQueue.retry(job.id())))
            .map(ReportRenditionController::answered)
            .defaultIfEmpty(ResponseEntity.status(HttpStatus.CONFLICT).build());
    }

    /**
     * Withdraws a rendition that has not started.
     *
     * @param  reportId the report.
     * @param  jobId    the rendition's job.
     * @return          the cancelled job, or {@code 409} when it has started.
     */
    @DeleteMapping(JOB_PATH)
    public Mono<ResponseEntity<Map<String, Object>>> cancel(
        @PathVariable final UUID reportId, @PathVariable final String jobId) {

        return ownJob(reportId, jobId).flatMap(job -> ReactorFlow.toMono(jobQueue.cancel(job.id())))
            .map(ReportRenditionController::answered)
            .defaultIfEmpty(ResponseEntity.status(HttpStatus.CONFLICT).build());
    }

    private Mono<Job> ownJob(final UUID reportId, final String jobId) {

        return ReactorFlow.toMono(jobQueue.find(jobId)).filter(job -> job.key().equals(reportId.toString()));
    }

    private static ResponseEntity<Map<String, Object>> answered(final Job job) {

        return ResponseEntity.ok(statusOf(job));
    }

    // A plain map rather than the Job record: the application decides what a client sees of a job, and the
    // serializer writes a map as JSON on every codec.
    private static Map<String, Object> statusOf(final Job job) {

        final Map<String, Object> status = new LinkedHashMap<>();
        status.put("id", job.id());
        status.put("state", job.state().name());
        status.put("attempts", job.attempts());
        status.put("instruction", job.payload());
        status.put("dueAt", job.dueAt().toString());
        status.put("enqueuedAt", job.enqueuedAt().toString());
        final String lastError = job.lastError();

        if (lastError != null) {

            status.put("lastError", lastError);
        }
        return status;
    }
}
