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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy;

import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;

/**
 * Clears a subject's recorded audit values over a reactive client.
 *
 * <p>
 * The reactive peer of the blocking trail erasure, over the same shared
 * {@code entity_history} table. It empties the recorded state and keeps the
 * revision: what survives is which entity changed, in what way, when and by
 * whom; what does not survive is the field values an erasure has just
 * removed from the live rows.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Long> cleared = trailErasure.eraseTrail(SubjectRef.of("Customer", customerId.toString()));
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectTrailErasurePort
 * @since  0.9.0
 */
public class R2dbcSubjectTrailErasure {

    /** Empties the recorded state of the subject's own revisions. */
    private static final String CLEAR_SUBJECT_SQL = "UPDATE entity_history SET state_json = '{}' "
        + "WHERE entity_type = :type AND entity_id = :id AND state_json <> '{}'";

    /** The client the statements run through. */
    private final DatabaseClient databaseClient;

    /**
     * Creates a trail eraser over the application's connection factory.
     *
     * @param databaseClient the client the statements run through.
     */
    public R2dbcSubjectTrailErasure(final DatabaseClient databaseClient) {

        this.databaseClient = databaseClient;
    }

    /**
     * Clears the recorded state of every revision belonging to the
     * subject.
     *
     * @param  subject the data subject whose trail is being erased.
     * @return         how many revisions had their state cleared.
     */
    public Mono<Long> eraseTrail(final SubjectRef subject) {

        return databaseClient.sql(CLEAR_SUBJECT_SQL)
            .bind("type", subject.subjectType())
            .bind("id", subject.subjectId())
            .fetch()
            .rowsUpdated();
    }
}
