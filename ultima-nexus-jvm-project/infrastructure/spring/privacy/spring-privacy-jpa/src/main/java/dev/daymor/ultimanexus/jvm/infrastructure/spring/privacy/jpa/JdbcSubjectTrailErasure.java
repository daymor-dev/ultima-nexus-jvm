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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa;

import java.util.Collections;
import java.util.List;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectTrailErasurePort;

/**
 * Clears a subject's recorded audit values while keeping the trail's shape.
 *
 * <p>
 * A snapshot trail holds every value an erasure has just removed from the
 * live rows, so leaving it untouched would mean the data is still readable
 * through the history endpoint. Deleting the revisions outright would erase
 * the evidence that the entity ever changed — and that the erasure itself
 * happened.
 * </p>
 *
 * <p>
 * The resolution is to empty the recorded state and keep the revision. What
 * survives is the skeleton a compliance review needs: which entity changed,
 * in what way, when, and by whom. What does not survive is the field values.
 * </p>
 *
 * <p>
 * Only the subject's own rows are cleared, plus the rows of the entities
 * their data reaches. An entity type unrelated to the subject keeps its
 * trail intact.
 * </p>
 *
 * {@snippet :
 *
 * long clearedRevisions = trailErasure.eraseTrail(SubjectRef.of("Customer", customerId.toString()));
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectTrailErasurePort
 * @since  0.9.0
 */
public class JdbcSubjectTrailErasure implements SubjectTrailErasurePort {

    /** Empties a revision's recorded values, leaving the revision itself in place. */
    private static final String CLEAR_STATE = "UPDATE entity_history SET state_json = '{}' ";

    /** Skips revisions already cleared, so a repeated erasure reports zero rather than the same rows again. */
    private static final String NOT_ALREADY_CLEARED = " AND state_json <> '{}'";

    /** Empties the recorded state of the subject's own revisions. */
    private static final String CLEAR_SUBJECT_SQL
        = CLEAR_STATE + "WHERE entity_type = ? AND entity_id = ?" + NOT_ALREADY_CLEARED;

    /** Empties the recorded state of a related entity's revisions. */
    private static final String CLEAR_RELATED_SQL
        = CLEAR_STATE + "WHERE entity_type = ? AND entity_id IN (%s)" + NOT_ALREADY_CLEARED;

    /** The template the statements run through. */
    private final JdbcTemplate jdbcTemplate;

    /** Names the entities and rows a subject's data reaches. */
    private final SubjectTrailScope scope;

    /**
     * Creates a trail eraser over the application's data source.
     *
     * @param jdbcTemplate the template the statements run through.
     * @param scope        names the rows a subject's data reaches.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The template and scope are shared singleton collaborators supplied by the container.")
    public JdbcSubjectTrailErasure(final JdbcTemplate jdbcTemplate, final SubjectTrailScope scope) {

        this.jdbcTemplate = jdbcTemplate;
        this.scope = scope;
    }

    @Override
    @Transactional
    public long eraseTrail(final SubjectRef subject) {

        long cleared = jdbcTemplate.update(CLEAR_SUBJECT_SQL, subject.subjectType(), subject.subjectId());

        for (final SubjectTrailScope.TrailRows rows: scope.rowsFor(subject)) {

            cleared += clearRelated(rows);
        }
        return cleared;
    }

    private long clearRelated(final SubjectTrailScope.TrailRows rows) {

        final List<String> ids = rows.entityIds();

        if (ids.isEmpty()) {

            return 0L;
        }
        final String placeholders = String.join(", ", Collections.nCopies(ids.size(), "?"));
        final Object[] arguments = new Object[ids.size() + 1];
        arguments[0] = rows.entityType();
        System.arraycopy(ids.toArray(), 0, arguments, 1, ids.size());
        return jdbcTemplate.update(String.format(CLEAR_RELATED_SQL, placeholders), arguments);
    }
}
