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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.security.MaskedReadWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldWrites;
import dev.daymor.ultimanexus.jvm.application.contract.security.WriteKind;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link HtmxRestrictedWrites}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxRestrictedWritesTest {

    /** The salary a submission carries. */
    private static final String SALARY_TEXT = "50000";

    /** The restricted, required field. */
    private static final String SALARY = "salary";

    /** The role admitted to write it. */
    private static final String PAYROLL = "PAYROLL";

    /** The entity's restricted fields. */
    private static final RestrictedFieldWrites WRITES
        = RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite(SALARY, Set.of(PAYROLL), true)));

    /** The role reading the masked field in full. */
    private static final String ADMIN = "ADMIN";

    /** The field a viewer without ADMIN is shown masked. */
    private static final String TAX_ID = "taxId";

    /** The entity's restricted fields and the field read masked. */
    private static final RestrictedFieldWrites WITH_MASKED
        = RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite(SALARY, Set.of(PAYROLL), true)),
            List.of(new MaskedReadWrite(TAX_ID, Set.of(ADMIN), MaskStrategy.LAST_FOUR)));

    /** A viewer holding the role. */
    private static final UiViewer PAYROLL_CLERK = UiViewer.signedIn("jane", Set.of(PAYROLL));

    /** A viewer holding none of it. */
    private static final UiViewer LISTENER = UiViewer.signedIn("joe", Set.of("LISTENER"));

    @Test
    void shouldMarkTheFieldRequiredOnCreateWhenTheViewerHoldsTheRole() {

        final Map<String, Object> attributes
            = HtmxRestrictedWrites.formAttributes(WRITES, PAYROLL_CLERK, WriteKind.CREATE);

        assertThat(attributes).containsEntry(HtmxRestrictedWrites.HIDDEN_KEY, Set.of())
            .containsEntry(HtmxRestrictedWrites.REQUIRED_KEY, Set.of(SALARY))
            .containsEntry(HtmxRestrictedWrites.CREATE_BLOCKED_KEY, List.of());
    }

    @Test
    void shouldHideTheFieldAndBlockTheCreateWhenTheViewerLacksTheRole() {

        final Map<String, Object> attributes = HtmxRestrictedWrites.formAttributes(WRITES, LISTENER, WriteKind.CREATE);

        assertThat(attributes).containsEntry(HtmxRestrictedWrites.HIDDEN_KEY, Set.of(SALARY))
            .containsEntry(HtmxRestrictedWrites.REQUIRED_KEY, Set.of())
            .containsEntry(HtmxRestrictedWrites.CREATE_BLOCKED_KEY, List.of(SALARY));
    }

    @Test
    void shouldHideTheFieldButAllowTheEditWhenTheViewerLacksTheRole() {

        final Map<String, Object> attributes = HtmxRestrictedWrites.formAttributes(WRITES, LISTENER, WriteKind.REPLACE);

        assertThat(attributes).containsEntry(HtmxRestrictedWrites.HIDDEN_KEY, Set.of(SALARY))
            .containsEntry(HtmxRestrictedWrites.CREATE_BLOCKED_KEY, List.of());
    }

    @Test
    void shouldAcceptTheFieldFromViewerHoldingTheRole() {

        assertThatCode(
            () -> HtmxRestrictedWrites.enforce(WRITES, PAYROLL_CLERK, WriteKind.CREATE, field -> SALARY_TEXT))
            .doesNotThrowAnyException();
    }

    @Test
    void shouldRefuseWithForbiddenWhenTheViewerSuppliesTheFieldWithoutTheRole() {

        assertThatThrownBy(
            () -> HtmxRestrictedWrites.enforce(WRITES, LISTENER, WriteKind.REPLACE, field -> SALARY_TEXT))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                refused -> assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void shouldRefuseWithBadRequestNamingTheFieldWhenCreateLeavesItBlank() {

        assertThatThrownBy(() -> HtmxRestrictedWrites.enforce(WRITES, PAYROLL_CLERK, WriteKind.CREATE, field -> " "))
            .isInstanceOfSatisfying(ResponseStatusException.class, refused -> {

                assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(refused.getReason()).contains(SALARY);
            });
    }

    @Test
    void shouldRefuseWithBadRequestWhenTheSubmissionCarriesTheMaskTheViewerIsShown() {

        assertThatThrownBy(() -> HtmxRestrictedWrites.enforce(WITH_MASKED, PAYROLL_CLERK, WriteKind.REPLACE,
            HtmxRestrictedWritesTest::maskedSubmission))
            .isInstanceOfSatisfying(ResponseStatusException.class, refused -> {

                assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(refused.getReason()).contains(TAX_ID);
            });
    }

    @Test
    void shouldNeitherHideNorRequireFieldThatIsOnlyReadMasked() {

        final Map<String, Object> attributes
            = HtmxRestrictedWrites.formAttributes(WITH_MASKED, PAYROLL_CLERK, WriteKind.CREATE);

        assertThat(attributes).containsEntry(HtmxRestrictedWrites.HIDDEN_KEY, Set.of())
            .containsEntry(HtmxRestrictedWrites.REQUIRED_KEY, Set.of(SALARY));
    }

    @Test
    void shouldHideTheMaskedFieldOnAnEditSoTheStoredValueIsKept() {

        final Map<String, Object> editing
            = HtmxRestrictedWrites.formAttributes(WITH_MASKED, PAYROLL_CLERK, WriteKind.REPLACE);
        final Map<String, Object> creating
            = HtmxRestrictedWrites.formAttributes(WITH_MASKED, PAYROLL_CLERK, WriteKind.CREATE);
        final Map<String, Object> reader = HtmxRestrictedWrites.formAttributes(WITH_MASKED,
            UiViewer.signedIn("ada", Set.of(PAYROLL, ADMIN)), WriteKind.REPLACE);

        assertThat(editing).containsEntry(HtmxRestrictedWrites.HIDDEN_KEY, Set.of(TAX_ID));
        assertThat(creating).containsEntry(HtmxRestrictedWrites.HIDDEN_KEY, Set.of());
        assertThat(reader).containsEntry(HtmxRestrictedWrites.HIDDEN_KEY, Set.of());
    }

    @Test
    void shouldAcceptAnEditThatSubmitsNothingForTheHiddenMaskedField() {

        assertThatCode(() -> HtmxRestrictedWrites.enforce(WITH_MASKED, PAYROLL_CLERK, WriteKind.REPLACE,
            Map.of(SALARY, SALARY_TEXT)::get)).doesNotThrowAnyException();
    }

    private static String maskedSubmission(final String field) {

        if (TAX_ID.equals(field)) {

            return "***6789";
        }
        return SALARY_TEXT;
    }
}
