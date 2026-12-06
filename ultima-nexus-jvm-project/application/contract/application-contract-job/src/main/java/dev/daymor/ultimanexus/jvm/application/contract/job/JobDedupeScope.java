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

package dev.daymor.ultimanexus.jvm.application.contract.job;

/**
 * How long a {@linkplain JobRequest#dedupeKey() dedupe key} keeps a repeated
 * request from creating another job.
 *
 * <p>
 * A job that ended without doing its work — a refused call, a partial answer —
 * can never be queued again for the same subject while its key still blocks.
 * {@link #WHILE_ACTIVE} ends the key's effect with the job.
 * </p>
 *
 * {@snippet :
 *
 * JobDefinition batch = JobDefinition.of("ai.backfill").withDedupeScope(JobDedupeScope.WHILE_ACTIVE);
 * }
 *
 * @author Malcolm Rozé
 * @see    JobDefinition#dedupeScope()
 * @since  0.9.0
 */
public enum JobDedupeScope {

    /** The key collides with every job of the kind that ever carried it, finished or not. */
    ALWAYS,

    /**
     * The key collides only with a job still waiting or running; once that job
     * has succeeded, failed or been cancelled, the same key can be queued
     * again.
     */
    WHILE_ACTIVE
}
