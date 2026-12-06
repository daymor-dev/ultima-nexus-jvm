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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;

/**
 * Names the audit-trail rows a subject's data reaches.
 *
 * <p>
 * An erasure clears the trail of the subject's own entity and of every
 * entity holding their data — but not of unrelated entities, whose trails
 * describe other people's changes and must survive. The generated privacy
 * glue implements this by reporting the row identifiers it erased, which is
 * the only place that knows which rows belonged to the subject.
 * </p>
 *
 * <p>
 * An application with no audited related entities supplies
 * {@link #none()}, and only the subject's own trail is cleared.
 * </p>
 *
 * {@snippet :
 *
 * SubjectTrailScope scope = subject -> List.of(SubjectTrailScope.TrailRows.of("Order", orderIds));
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcSubjectTrailErasure
 * @since  0.9.0
 */
@FunctionalInterface
public interface SubjectTrailScope {

    /**
     * A scope reaching no related entity — the subject's own trail only.
     *
     * @return the empty scope.
     */
    static SubjectTrailScope none() {

        return subject -> List.of();
    }

    /**
     * Returns the related-entity rows whose trail belongs to this subject.
     *
     * @param  subject the data subject being erased.
     * @return         the rows per entity, empty when the subject's data
     *                 reaches no other audited entity.
     */
    List<TrailRows> rowsFor(SubjectRef subject);

    /**
     * One audited entity's rows belonging to a subject.
     *
     * @param  entityType the audited entity's simple name, never
     *                    {@code null} or blank.
     * @param  entityIds  the row identifiers, rendered as text —
     *                    unmodifiable.
     * @author            Malcolm Rozé
     * @since             0.9.0
     */
    record TrailRows(String entityType, List<String> entityIds) {

        /**
         * Creates a row set, rejecting a {@code null} or blank entity type
         * and defensively copying the identifiers.
         *
         * @param entityType the audited entity's simple name.
         * @param entityIds  the row identifiers.
         */
        public TrailRows {

            Objects.requireNonNull(entityType, "entityType");
            Objects.requireNonNull(entityIds, "entityIds");

            if (entityType.isBlank()) {

                throw new IllegalArgumentException("entityType must not be blank");
            }
            entityIds = Collections.unmodifiableList(new ArrayList<>(entityIds));
        }

        /**
         * Creates a row set.
         *
         * @param  entityType the audited entity's simple name.
         * @param  entityIds  the row identifiers.
         * @return            the row set.
         */
        public static TrailRows of(final String entityType, final List<String> entityIds) {

            return new TrailRows(entityType, entityIds);
        }
    }
}
