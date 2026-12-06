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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

/**
 * The fragments the background-job statements are assembled from.
 *
 * {@snippet :
 *
 * String complete = JobSqlFragments.UPDATE + "state = 'SUCCEEDED'" + JobSqlFragments.STILL_CLAIMED;
 * }
 *
 * @author Malcolm Rozé
 * @see    JobStatement
 * @since  0.9.0
 */
final class JobSqlFragments {

    /** The columns every read projects, in the order the stores map them. */
    static final String COLUMNS
        = "id, tenant_id, kind, job_key, dedupe_key, payload, state, attempts, last_error, due_at, enqueued_at";

    /** The projection prefix every read shares. */
    static final String SELECT = "SELECT " + COLUMNS + " FROM background_job ";

    /** The start of every statement that changes a job. */
    static final String UPDATE = "UPDATE background_job SET ";

    /** Clears the claim and stamps the change, as every transition out of running does. */
    static final String RELEASE = "claim_token = NULL, updated_at = :now, ";

    /** Restricts a transition to a job still running under the claim that ends it. */
    static final String STILL_CLAIMED = " WHERE id = :id AND state = 'RUNNING' AND claim_token = :token";

    /** Returns the changed row, for the transitions that answer with the job. */
    static final String RETURNING = " RETURNING " + COLUMNS;

    /** Confines a read or a client's change to the caller's tenant's jobs. */
    static final String OF_TENANT = "WHERE tenant_id = :tenant AND ";

    /** Records the failure reason a transition carries. */
    static final String RECORD_ERROR = "last_error = :error";

    /** Cancels the waiting jobs a newer one replaces. */
    static final String SUPERSEDE = "UPDATE background_job o SET state = 'CANCELLED', last_error = :reason, "
        + "updated_at = :now WHERE o.state = 'PENDING' AND o.key_policy = 'REPLACE' AND EXISTS (SELECT 1 "
        + "FROM background_job n WHERE n.tenant_id = o.tenant_id AND n.kind = o.kind AND n.job_key = o.job_key "
        + "AND n.state <> 'CANCELLED' "
        + "AND n.seq > o.seq)";

    private JobSqlFragments() {

        // Not instantiable
    }
}
