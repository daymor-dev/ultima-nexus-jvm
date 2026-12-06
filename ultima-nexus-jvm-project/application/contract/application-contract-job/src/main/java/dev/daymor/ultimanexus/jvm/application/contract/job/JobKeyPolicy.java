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
 * What a newer job for a key does to the older ones still waiting.
 *
 * <p>
 * Jobs of one kind that share a key always run one at a time, oldest first,
 * so the work for one subject — one track, one account, one document — is
 * never done concurrently or out of order. The policy decides whether an
 * older job still waiting is worth running once a newer one exists.
 * </p>
 *
 * {@snippet :
 *
 * JobDefinition transcode = JobDefinition.of("transcode").withKeyPolicy(JobKeyPolicy.REPLACE);
 * }
 *
 * @author Malcolm Rozé
 * @see    JobDefinition
 * @since  0.9.0
 */
public enum JobKeyPolicy {

    /** Every job for the key runs, in the order it was enqueued. */
    QUEUE,

    /**
     * A newer job for the key cancels the older ones still waiting.
     *
     * <p>
     * For work whose newest request makes every earlier one pointless — the
     * conversion of a file that has since been replaced would only be
     * overwritten, or worse, finish last and put the replaced output back.
     * A job already running is left to finish.
     * </p>
     */
    REPLACE
}
