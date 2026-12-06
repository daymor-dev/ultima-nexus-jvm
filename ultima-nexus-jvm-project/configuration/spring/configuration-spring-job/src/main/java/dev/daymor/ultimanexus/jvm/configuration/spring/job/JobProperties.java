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

package dev.daymor.ultimanexus.jvm.configuration.spring.job;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorkerSettings;

/**
 * The per-environment values the background-job worker reads.
 *
 * <p>
 * How often to poll and how long to keep finished jobs differ between a
 * development machine and a deployment; how a kind's jobs run — retries,
 * deadline, concurrency — stays on the handler's definition, so the two never
 * disagree about the same setting. {@code ultima-nexus.job.worker.enabled=false}
 * keeps an instance from running jobs while it still enqueues them.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.job.poll-interval=2s
 * ultima-nexus.job.start-delay=5s
 * ultima-nexus.job.lease-grace=1m
 * ultima-nexus.job.retention=7d
 * ultima-nexus.job.shutdown-grace=10s
 * ultima-nexus.job.initialize-schema=true
 * }
 *
 * @param  pollInterval     the pause between two polls of the queue.
 * @param  startDelay       how long after startup the first poll runs.
 * @param  leaseGrace       how long past a kind's deadline a claim lasts before
 *                          another worker may take the job over.
 * @param  retention        how long a succeeded or cancelled job is kept.
 * @param  shutdownGrace    how long a stopping worker waits to hand its running
 *                          jobs back.
 * @param  initializeSchema whether the job table is created at startup when
 *                          it is missing; an application whose generated
 *                          migration chain holds it ({@code background-jobs})
 *                          sets this to {@code false}.
 * @author                  Malcolm Rozé
 * @see                     JobWorkerSettings
 * @since                   0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.job")
public record JobProperties(
    @DefaultValue("2s") Duration pollInterval, @DefaultValue("5s") Duration startDelay,
    @DefaultValue("1m") Duration leaseGrace, @DefaultValue("7d") Duration retention,
    @DefaultValue("10s") Duration shutdownGrace, @DefaultValue("true") boolean initializeSchema) {

    /**
     * Returns the settings a worker runs with.
     *
     * {@snippet :
     *
     * JobWorkerSettings settings = properties.toSettings();
     * }
     *
     * @return the worker settings.
     */
    public JobWorkerSettings toSettings() {

        return new JobWorkerSettings(pollInterval, startDelay, leaseGrace, retention, shutdownGrace);
    }
}
