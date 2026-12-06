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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SubjectRef}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SubjectRefTest {

    /** The subject entity type used across the tests. */
    private static final String SUBJECT_TYPE = "Customer";

    /** The subject identifier used across the tests. */
    private static final String SUBJECT_ID = "019f94e3-50b1-7151-845f-24c85e72e700";

    /** The tenant used by the tenant-scoped tests. */
    private static final String TENANT = "acme";

    /** The component name reported when the subject type is rejected. */
    private static final String SUBJECT_TYPE_FIELD = "subjectType";

    /** The component name reported when the subject id is rejected. */
    private static final String SUBJECT_ID_FIELD = "subjectId";

    @Test
    void shouldCarryTenantWhenTenantScoped() {

        final SubjectRef subject = SubjectRef.of(SUBJECT_TYPE, SUBJECT_ID, TENANT);

        assertThat(subject.subjectType()).isEqualTo(SUBJECT_TYPE);
        assertThat(subject.subjectId()).isEqualTo(SUBJECT_ID);
        assertThat(subject.tenant()).isEqualTo(TENANT);
    }

    @Test
    void shouldHaveNoTenantWhenSingleTenant() {

        final SubjectRef subject = SubjectRef.of(SUBJECT_TYPE, SUBJECT_ID);

        assertThat(subject.tenant()).isNull();
    }

    @Test
    void shouldDistinguishSameIdentifierAcrossTenants() {

        final SubjectRef first = SubjectRef.of(SUBJECT_TYPE, SUBJECT_ID, "tenant-a");
        final SubjectRef second = SubjectRef.of(SUBJECT_TYPE, SUBJECT_ID, "tenant-b");

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void shouldRejectNullSubjectType() {

        assertThatThrownBy(() -> SubjectRef.of(null, SUBJECT_ID)).isInstanceOf(NullPointerException.class)
            .hasMessage(SUBJECT_TYPE_FIELD);
    }

    @Test
    void shouldRejectNullSubjectId() {

        assertThatThrownBy(() -> SubjectRef.of(SUBJECT_TYPE, null)).isInstanceOf(NullPointerException.class)
            .hasMessage(SUBJECT_ID_FIELD);
    }

    @Test
    void shouldRejectBlankSubjectType() {

        assertThatThrownBy(() -> SubjectRef.of("  ", SUBJECT_ID)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(SUBJECT_TYPE_FIELD);
    }

    @Test
    void shouldRejectBlankSubjectId() {

        assertThatThrownBy(() -> SubjectRef.of(SUBJECT_TYPE, "")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(SUBJECT_ID_FIELD);
    }
}
