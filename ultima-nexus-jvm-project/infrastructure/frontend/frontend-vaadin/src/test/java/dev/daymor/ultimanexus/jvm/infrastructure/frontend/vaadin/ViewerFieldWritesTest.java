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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrites;
import dev.daymor.ultimanexus.jvm.application.contract.security.WriteKind;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ViewerFieldWrites}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ViewerFieldWritesTest {

    /** The salary a submission carries. */
    private static final String SALARY_TEXT = "1";

    /** The restricted, required field. */
    private static final String SALARY = "salary";

    /** The role admitted to write it. */
    private static final String PAYROLL = "PAYROLL";

    /** The entity's restricted fields. */
    private static final RestrictedFieldWrites WRITES
        = RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite(SALARY, Set.of(PAYROLL), true)));

    /** A viewer holding the role. */
    private static final ViewerFieldWrites PAYROLL_CLERK
        = new ViewerFieldWrites(UiViewer.signedIn("jane", Set.of(PAYROLL)), WRITES);

    /** A viewer holding none of it. */
    private static final ViewerFieldWrites LISTENER
        = new ViewerFieldWrites(UiViewer.signedIn("joe", Set.of("LISTENER")), WRITES);

    @Test
    void shouldMarkTheFieldRequiredOnlyOnCreateByViewerHoldingItsRole() {

        assertThat(PAYROLL_CLERK.markedRequired(SALARY, WriteKind.CREATE)).isTrue();
        assertThat(PAYROLL_CLERK.markedRequired(SALARY, WriteKind.REPLACE)).isFalse();
        assertThat(LISTENER.markedRequired(SALARY, WriteKind.CREATE)).isFalse();
    }

    @Test
    void shouldBlockTheCreateOnlyForViewerLackingTheRole() {

        assertThat(LISTENER.blocking(WriteKind.CREATE)).containsExactly(SALARY);
        assertThat(LISTENER.blocking(WriteKind.REPLACE)).isEmpty();
        assertThat(PAYROLL_CLERK.blocking(WriteKind.CREATE)).isEmpty();
    }

    @Test
    void shouldTreatBlankSubmissionAsMissingField() {

        assertThat(PAYROLL_CLERK.refusal(values(" "), WriteKind.CREATE)).get()
            .extracting(RestrictedFieldWrites.Refusal::reason)
            .isEqualTo(RestrictedFieldWrites.Reason.MISSING);
    }

    @Test
    void shouldRefuseTheFieldFromViewerLackingTheRoleAndAcceptItFromOneHoldingIt() {

        assertThat(LISTENER.refusal(values(SALARY_TEXT), WriteKind.REPLACE)).get()
            .extracting(RestrictedFieldWrites.Refusal::reason)
            .isEqualTo(RestrictedFieldWrites.Reason.NOT_PERMITTED);
        assertThat(PAYROLL_CLERK.refusal(values(SALARY_TEXT), WriteKind.CREATE)).isEmpty();
    }

    private static Map<String, @Nullable String> values(final @Nullable String salary) {

        final Map<String, @Nullable String> values = new HashMap<>();
        values.put(SALARY, salary);
        return values;
    }
}
