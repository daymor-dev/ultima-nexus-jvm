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

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link JdbcSubjectTrailErasure}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcSubjectTrailErasureTest {

    /** The subject entity type. */
    private static final String CUSTOMER = "Customer";

    /** A related audited entity type. */
    private static final String ORDER = "Order";

    /** The subject identifier. */
    private static final String CUSTOMER_ID = "cust-1";

    /** The first related row identifier. */
    private static final String ORDER_ID = "ord-1";

    /** The second related row identifier. */
    private static final String OTHER_ORDER_ID = "ord-2";

    /** The subject the erasure is about. */
    private static final SubjectRef SUBJECT = SubjectRef.of(CUSTOMER, CUSTOMER_ID);

    /** Revisions the subject's own trail holds. */
    private static final int SUBJECT_REVISIONS = 2;

    /** Revisions the related entity's trail holds. */
    private static final int RELATED_REVISIONS = 3;

    /** Distinguishes the statement clearing the subject's own trail. */
    private static final String SUBJECT_CLAUSE = "entity_id = ?";

    /** Distinguishes the statement clearing a related entity's trail. */
    private static final String RELATED_CLAUSE = "entity_id IN";

    /** The template the erasure runs statements through. */
    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

    @Test
    void shouldClearTheSubjectsOwnTrail() {

        given(jdbcTemplate.update(contains(SUBJECT_CLAUSE), eq(CUSTOMER), eq(CUSTOMER_ID)))
            .willReturn(SUBJECT_REVISIONS);

        final long cleared = new JdbcSubjectTrailErasure(jdbcTemplate, SubjectTrailScope.none()).eraseTrail(SUBJECT);

        assertThat(cleared).isEqualTo(SUBJECT_REVISIONS);
    }

    @Test
    void shouldAlsoClearRelatedEntityRowsBelongingToTheSubject() {

        given(jdbcTemplate.update(contains(SUBJECT_CLAUSE), eq(CUSTOMER), eq(CUSTOMER_ID)))
            .willReturn(SUBJECT_REVISIONS);
        given(jdbcTemplate.update(contains(RELATED_CLAUSE), eq(ORDER), eq(ORDER_ID), eq(OTHER_ORDER_ID)))
            .willReturn(RELATED_REVISIONS);
        final SubjectTrailScope scope
            = subject -> List.of(SubjectTrailScope.TrailRows.of(ORDER, List.of(ORDER_ID, OTHER_ORDER_ID)));

        final long cleared = new JdbcSubjectTrailErasure(jdbcTemplate, scope).eraseTrail(SUBJECT);

        assertThat(cleared).isEqualTo(SUBJECT_REVISIONS + (long) RELATED_REVISIONS);
    }

    @Test
    void shouldBindOnePlaceholderPerRelatedRow() {

        final SubjectTrailScope scope
            = subject -> List.of(SubjectTrailScope.TrailRows.of(ORDER, List.of(ORDER_ID, OTHER_ORDER_ID)));

        new JdbcSubjectTrailErasure(jdbcTemplate, scope).eraseTrail(SUBJECT);

        final ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        then(jdbcTemplate).should().update(sql.capture(), eq(ORDER), eq(ORDER_ID), eq(OTHER_ORDER_ID));
        assertThat(sql.getValue()).contains("IN (?, ?)");
    }

    @Test
    void shouldSkipRelatedEntityHoldingNoRowsForTheSubject() {

        final SubjectTrailScope scope = subject -> List.of(SubjectTrailScope.TrailRows.of(ORDER, List.of()));

        new JdbcSubjectTrailErasure(jdbcTemplate, scope).eraseTrail(SUBJECT);

        then(jdbcTemplate).should(never()).update(contains(RELATED_CLAUSE), any(Object[].class));
    }

    @Test
    void shouldKeepTheRelatedRowIdentifiersItWasGiven() {

        assertThat(SubjectTrailScope.TrailRows.of(ORDER, List.of(ORDER_ID)).entityIds()).containsExactly(ORDER_ID);
    }
}
