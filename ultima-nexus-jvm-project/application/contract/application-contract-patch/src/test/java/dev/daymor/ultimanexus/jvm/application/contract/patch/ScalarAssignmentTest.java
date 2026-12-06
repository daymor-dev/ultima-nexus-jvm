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

package dev.daymor.ultimanexus.jvm.application.contract.patch;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ScalarAssignment} factory methods and
 * canonical-constructor validation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ScalarAssignmentTest {

    /** Sample scalar attribute name. */
    private static final String STATUS = "status";

    /** Sample embedded-attribute dotted path. */
    private static final String CITY_PATH = "address.city";

    /** Sample association attribute name. */
    private static final String CATEGORY = "category";

    /** Sample scalar value. */
    private static final String ARCHIVED = "ARCHIVED";

    /** Sample embedded-scalar value. */
    private static final String TOKYO = "Tokyo";

    @Test
    void shouldBuildScalarAssignment() {

        final ScalarAssignment assignment = ScalarAssignment.scalar(STATUS, ARCHIVED);

        assertThat(assignment.attributePath()).isEqualTo(STATUS);
        assertThat(assignment.kind()).isEqualTo(AssignmentKind.SCALAR);
        assertThat(assignment.value()).isEqualTo(ARCHIVED);
    }

    @Test
    void shouldBuildEmbeddedScalarAssignment() {

        final ScalarAssignment assignment = ScalarAssignment.embeddedScalar(CITY_PATH, TOKYO);

        assertThat(assignment.attributePath()).isEqualTo(CITY_PATH);
        assertThat(assignment.kind()).isEqualTo(AssignmentKind.EMBEDDED_SCALAR);
        assertThat(assignment.value()).isEqualTo(TOKYO);
    }

    @Test
    void shouldBuildFkReferenceAssignmentCarryingTheTargetId() {

        final UUID categoryId = UUID.randomUUID();

        final ScalarAssignment assignment = ScalarAssignment.fkReference(CATEGORY, categoryId);

        assertThat(assignment.attributePath()).isEqualTo(CATEGORY);
        assertThat(assignment.kind()).isEqualTo(AssignmentKind.FK_REFERENCE);
        assertThat(assignment.value()).isEqualTo(categoryId);
    }

    @Test
    void shouldAllowNullValueToClearOrDetach() {

        assertThat(ScalarAssignment.scalar("note", null).value()).isNull();
        assertThat(ScalarAssignment.fkReference(CATEGORY, null).value()).isNull();
    }

    @Test
    void shouldRejectNullAttributePath() {

        assertThatNullPointerException().isThrownBy(() -> new ScalarAssignment(null, AssignmentKind.SCALAR, "x"))
            .withMessageContaining("attributePath");
    }

    @Test
    void shouldRejectNullKind() {

        assertThatNullPointerException().isThrownBy(() -> new ScalarAssignment(STATUS, null, "x"))
            .withMessageContaining("kind");
    }

    @Test
    void shouldRejectBlankAttributePath() {

        assertThatThrownBy(() -> ScalarAssignment.scalar("   ", "x")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("blank");
    }
}
