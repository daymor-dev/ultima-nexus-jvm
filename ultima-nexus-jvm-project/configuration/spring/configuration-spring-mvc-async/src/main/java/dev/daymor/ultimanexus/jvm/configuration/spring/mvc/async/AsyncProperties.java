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

package dev.daymor.ultimanexus.jvm.configuration.spring.mvc.async;

import java.time.Duration;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration for the asynchronous operation runtime.
 *
 * <p>
 * Bound from {@code ultima-nexus.async.*}. Every value has a working
 * default, so an asynchronous operation returns {@code 202 Accepted} with a
 * pollable {@code /async/jobs/{id}} resource out of the box. The same
 * runtime serves business actions and long-running CRUD or bulk operations
 * alike.
 * </p>
 *
 * {@snippet lang="properties":
 * # application.properties (showing every default)
 * ultima-nexus.async.enabled    = true
 * ultima-nexus.async.store      = in-memory
 * ultima-nexus.async.jobs-path  = /async/jobs
 * ultima-nexus.async.ttl        = 30m
 * ultima-nexus.async.max-size   = 10000
 * }
 *
 * @param  enabled  when {@code true} (default), the async runtime is
 *                  registered; set {@code false} to disable it without
 *                  removing the dependency.
 * @param  store    the job-store backend — {@code in-memory} (default,
 *                  single-instance) or {@code redis} (shared, requires
 *                  Spring Data Redis on the classpath).
 * @param  jobsPath the base path of the job-status controller (default
 *                  {@code /async/jobs}); the {@code Location} header points
 *                  at {@code <jobsPath>/{id}}.
 * @param  ttl      the retention of a job (default 30 minutes); applied as
 *                  a native TTL by the Redis store.
 * @param  maxSize  the in-memory store's retention cap (default 10 000).
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@ConfigurationProperties(prefix = AsyncProperties.PREFIX)
public record AsyncProperties(
    @Nullable Boolean enabled, @Nullable String store, @Nullable String jobsPath, @Nullable Duration ttl,
    @Nullable Integer maxSize) {

    /** The configuration-property prefix. */
    public static final String PREFIX = "ultima-nexus.async";

    /** Default job-store backend. */
    private static final String DEFAULT_STORE = "in-memory";

    /** Default job-status controller base path. */
    private static final String DEFAULT_JOBS_PATH = "/async/jobs";

    /** Default job retention. */
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(30);

    /** Default in-memory retention cap. */
    private static final int DEFAULT_MAX_SIZE = 10_000;

    /**
     * Returns the resolved store backend, defaulting to
     * {@code in-memory}.
     *
     * @return the store backend name.
     */
    public String resolvedStore() {

        if (store == null) {

            return DEFAULT_STORE;
        }
        return store;
    }

    /**
     * Returns the resolved jobs path, defaulting to {@code /async/jobs}.
     *
     * @return the jobs path.
     */
    public String resolvedJobsPath() {

        if (jobsPath == null) {

            return DEFAULT_JOBS_PATH;
        }
        return jobsPath;
    }

    /**
     * Returns the resolved job retention, defaulting to 30 minutes.
     *
     * @return the retention.
     */
    public Duration resolvedTtl() {

        if (ttl == null) {

            return DEFAULT_TTL;
        }
        return ttl;
    }

    /**
     * Returns the resolved in-memory retention cap, defaulting to 10 000.
     *
     * @return the retention cap.
     */
    public int resolvedMaxSize() {

        if (maxSize == null) {

            return DEFAULT_MAX_SIZE;
        }
        return maxSize;
    }
}
