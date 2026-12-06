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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RestrictedFieldWrites}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RestrictedFieldWritesTest {

    /** The restricted field every create needs. */
    private static final String SALARY = "salary";

    /** The restricted field a create may leave out. */
    private static final String BONUS = "bonus";

    /** An unrestricted field. */
    private static final String NAME = "employeeName";

    /** The role admitted to write the salary. */
    private static final String PAYROLL = "PAYROLL";

    /** The role admitted to write the bonus. */
    private static final String FINANCE = "FINANCE";

    /** The employee a write names. */
    private static final String EMPLOYEE = "Jane";

    /** The bonus a write carries. */
    private static final String BONUS_VALUE = "100";

    /** The salary a write carries. */
    private static final String SALARY_VALUE = "50000";

    /** The entity's restricted fields. */
    private static final RestrictedFieldWrites WRITES
        = RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite(SALARY, Set.of(PAYROLL), true),
            new RestrictedFieldWrite(BONUS, Set.of(FINANCE), false)));

    /** The field a principal without ADMIN reads masked. */
    private static final String TAX_ID = "taxId";

    /** The role reading the tax id in full. */
    private static final String ADMIN = "ADMIN";

    /** What a principal without ADMIN reads of the tax id 123456789. */
    private static final String MASKED_TAX_ID = "***6789";

    /** The entity's restricted and masked fields. */
    private static final RestrictedFieldWrites WITH_MASKED
        = RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite(SALARY, Set.of(PAYROLL), true)),
            List.of(new MaskedReadWrite(TAX_ID, Set.of(ADMIN), MaskStrategy.LAST_FOUR)));

    /** A value that is not text, so never a mask. */
    private static final Integer NOT_TEXT = 42;

    /** A principal holding the payroll role only. */
    private static final RoleCheck PAYROLL_CLERK = RestrictedFieldWrites.heldBy(Set.of(PAYROLL));

    /** A principal holding no role. */
    private static final RoleCheck NOBODY = RestrictedFieldWrites.heldBy(Set.of());

    @Test
    void shouldAcceptCreateCarryingOnlyFieldsThePrincipalMayWrite() {

        final Map<String, Object> supplied = Map.of(SALARY, SALARY_VALUE, NAME, EMPLOYEE);

        assertThat(WRITES.refusal(supplied::get, WriteKind.CREATE, PAYROLL_CLERK)).isEmpty();
    }

    @Test
    void shouldRefuseFieldSuppliedWithoutItsRoleOnCreateAndReplace() {

        final Map<String, Object> supplied = Map.of(SALARY, SALARY_VALUE, BONUS, BONUS_VALUE);

        assertThat(WRITES.refusal(supplied::get, WriteKind.CREATE, PAYROLL_CLERK)).get()
            .isEqualTo(new RestrictedFieldWrites.Refusal(BONUS, RestrictedFieldWrites.Reason.NOT_PERMITTED));
        assertThat(WRITES.refusal(supplied::get, WriteKind.REPLACE, PAYROLL_CLERK)).get()
            .extracting(RestrictedFieldWrites.Refusal::field)
            .isEqualTo(BONUS);
    }

    @Test
    void shouldReportRequiredFieldMissingOnlyOnCreate() {

        final Map<String, Object> supplied = Map.of(NAME, EMPLOYEE);

        assertThat(WRITES.refusal(supplied::get, WriteKind.CREATE, PAYROLL_CLERK)).get()
            .isEqualTo(new RestrictedFieldWrites.Refusal(SALARY, RestrictedFieldWrites.Reason.MISSING));
        assertThat(WRITES.refusal(supplied::get, WriteKind.REPLACE, NOBODY)).isEmpty();
    }

    @Test
    void shouldReportRefusedFieldBeforeMissingOneSoTheCallerIsNeverToldToAddWhatWouldBeRefused() {

        final Map<String, Object> supplied = Map.of(BONUS, BONUS_VALUE);

        assertThat(WRITES.refusal(supplied::get, WriteKind.CREATE, NOBODY)).get()
            .extracting(RestrictedFieldWrites.Refusal::reason)
            .isEqualTo(RestrictedFieldWrites.Reason.NOT_PERMITTED);
    }

    @Test
    void shouldRaiseTheSurfaceExceptionNamingTheFieldWhenEnforcing() {

        assertThatThrownBy(() -> WRITES.enforce(Map.of(SALARY, SALARY_VALUE)::get, WriteKind.CREATE, NOBODY))
            .isInstanceOf(RestrictedFieldWriteException.class)
            .hasMessageContaining(SALARY);
        assertThatThrownBy(() -> WRITES.enforce(Map.<String, Object>of()::get, WriteKind.CREATE, PAYROLL_CLERK))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(SALARY);
        assertThatCode(() -> RestrictedFieldWrites.none().enforce(field -> null, WriteKind.CREATE, NOBODY))
            .doesNotThrowAnyException();
    }

    @Test
    void shouldListTheRequiredFieldsThePrincipalCanNeverSupply() {

        assertThat(WRITES.unwritableRequired(NOBODY)).containsExactly(SALARY);
        assertThat(WRITES.unwritableRequired(PAYROLL_CLERK)).isEmpty();
        assertThat(WRITES.writable(NAME, NOBODY)).as("an unrestricted field is always writable").isTrue();
        assertThat(WRITES.writable(BONUS, PAYROLL_CLERK)).isFalse();
    }

    @Test
    void shouldRejectRestrictionNamingNoRole() {

        assertThatThrownBy(() -> new RestrictedFieldWrite(SALARY, Set.of(), true))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseTheMaskThatPrincipalWithoutTheRoleWouldReadAsInvalidInput() {

        final Map<String, Object> supplied = Map.of(SALARY, SALARY_VALUE, TAX_ID, MASKED_TAX_ID);

        assertThat(WITH_MASKED.refusal(supplied::get, WriteKind.CREATE, PAYROLL_CLERK)).get()
            .isEqualTo(new RestrictedFieldWrites.Refusal(TAX_ID, RestrictedFieldWrites.Reason.MASKED_VALUE));
        assertThat(WITH_MASKED.refusal(supplied::get, WriteKind.REPLACE, PAYROLL_CLERK)).isPresent();
        assertThatThrownBy(() -> WITH_MASKED.enforce(supplied::get, WriteKind.CREATE, PAYROLL_CLERK))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(TAX_ID);
    }

    @Test
    void shouldAcceptRealValueOrCallerWhoReadsTheFieldInFull() {

        final RoleCheck admin = RestrictedFieldWrites.heldBy(Set.of(ADMIN, PAYROLL));

        assertThat(WITH_MASKED.refusal(Map.of(SALARY, SALARY_VALUE, TAX_ID, "987654321")::get, WriteKind.CREATE,
            PAYROLL_CLERK)).isEmpty();
        assertThat(
            WITH_MASKED.refusal(Map.of(SALARY, SALARY_VALUE, TAX_ID, MASKED_TAX_ID)::get, WriteKind.CREATE, admin))
            .isEmpty();
        assertThat(WITH_MASKED.refusal(Map.of(SALARY, SALARY_VALUE)::get, WriteKind.CREATE, PAYROLL_CLERK)).isEmpty();
    }

    @Test
    void shouldTellMaskFromRealValueForEveryStrategy() {

        final RoleCheck nobody = NOBODY;

        assertThat(new MaskedReadWrite(TAX_ID, Set.of(ADMIN), MaskStrategy.FULL).echoedBy("***", nobody)).isTrue();
        assertThat(new MaskedReadWrite(TAX_ID, Set.of(ADMIN), MaskStrategy.FULL).echoedBy("secret", nobody)).isFalse();
        assertThat(
            new MaskedReadWrite(TAX_ID, Set.of(ADMIN), MaskStrategy.DOMAIN_ONLY).echoedBy("***@acme.com", nobody))
            .isTrue();
        assertThat(new MaskedReadWrite(TAX_ID, Set.of(ADMIN), MaskStrategy.DOMAIN_ONLY).echoedBy("jo@acme.com", nobody))
            .isFalse();
        assertThat(new MaskedReadWrite(TAX_ID, Set.of(ADMIN), MaskStrategy.LENGTH_ONLY).echoedBy("*****", nobody))
            .isTrue();
        assertThat(new MaskedReadWrite(TAX_ID, Set.of(ADMIN), MaskStrategy.LENGTH_ONLY).echoedBy("abcde", nobody))
            .isFalse();
        assertThat(new MaskedReadWrite(TAX_ID, Set.of(ADMIN), MaskStrategy.LAST_FOUR).echoedBy(NOT_TEXT, nobody))
            .isFalse();
        assertThatThrownBy(() -> new MaskedReadWrite(TAX_ID, Set.of(ADMIN), MaskStrategy.EXCLUDE))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldReportFieldAsMaskedOnlyForPrincipalWithoutItsRoles() {

        assertThat(WITH_MASKED.readsMasked(TAX_ID, PAYROLL_CLERK)).isTrue();
        assertThat(WITH_MASKED.readsMasked(TAX_ID, RestrictedFieldWrites.heldBy(Set.of(ADMIN)))).isFalse();
        assertThat(WITH_MASKED.readsMasked(SALARY, NOBODY)).as("a write-restricted field is not masked").isFalse();
    }
}
