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

package dev.daymor.ultimanexus.jvm.configuration.spring.file;

import java.time.Duration;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * How the background derivation jobs the framework generates run, per job kind, bound from
 * {@code ultima-nexus.file.derivation.jobs}.
 *
 * <p>
 * A generated derivation has no handler of its own to state its concurrency, deadline and retry schedule, so they
 * are configured here by the job's kind — {@code <entity>.<attachment>.derive}, such as {@code track.stream.derive}.
 * A kind contains dots, so its key is written in brackets. Every value is optional: what is not set keeps the job
 * queue's default (one job at a time per instance, a ten-minute deadline, five attempts backing off from thirty
 * seconds to an hour), so an application that configures nothing runs exactly as before. A value no job could run
 * with (a concurrency of zero) fails the application's start.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.file.derivation.jobs[track.stream.derive].concurrency=2
 * ultima-nexus.file.derivation.jobs[track.stream.derive].deadline=20m
 * ultima-nexus.file.derivation.jobs[track.stream.derive].max-attempts=3
 * ultima-nexus.file.derivation.jobs[track.stream.derive].initial-delay=1m
 * }
 *
 * @param  jobs the tuning of each kind, keyed by the kind.
 * @author      Malcolm Rozé
 * @see         DerivationJobTuningAutoConfig
 * @since       0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.file.derivation")
public record DerivationJobProperties(@DefaultValue Map<String, Job> jobs) {

    /**
     * Canonical constructor copying the map, empty when none is configured.
     *
     * @param jobs the tuning of each kind.
     */
    public DerivationJobProperties {

        jobs = Map.copyOf(jobs);
    }

    /**
     * The tuning of one kind; every value that is {@code null} keeps the queue's default.
     *
     * @param  concurrency  how many jobs of the kind run at once on one instance.
     * @param  deadline     how long one attempt may run before it is stopped.
     * @param  maxAttempts  how many attempts a job gets before it is given up.
     * @param  initialDelay the wait before the first retry.
     * @param  multiplier   the factor the wait grows by after each failed attempt.
     * @param  maxDelay     the longest wait between two attempts.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record Job(
        @Nullable Integer concurrency, @Nullable Duration deadline, @Nullable Integer maxAttempts,
        @Nullable Duration initialDelay, @Nullable Double multiplier, @Nullable Duration maxDelay) {

    }
}
