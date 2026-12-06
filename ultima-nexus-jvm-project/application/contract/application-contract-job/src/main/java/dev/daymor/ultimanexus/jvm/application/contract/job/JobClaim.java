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

import java.util.Objects;

/**
 * A job one worker has claimed, and the token that proves the claim is still
 * its own.
 *
 * <p>
 * Every transition that ends an attempt carries the token and succeeds only
 * while the job is still running under it. A worker that outlived its lease
 * and lost the job to another therefore cannot overwrite what the other one
 * records: its late result is discarded rather than applied twice.
 * </p>
 *
 * {@snippet :
 *
 * boolean recorded = store.complete(claim, Instant.now());
 * }
 *
 * @param  job   the claimed job, in its running state.
 * @param  token what identifies this claim.
 * @author       Malcolm Rozé
 * @see          JobStorePort
 * @since        0.9.0
 */
public record JobClaim(Job job, String token) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param job   the claimed job.
     * @param token the claim token.
     */
    public JobClaim {

        Objects.requireNonNull(job, "job");
        Objects.requireNonNull(token, "token");
    }
}
