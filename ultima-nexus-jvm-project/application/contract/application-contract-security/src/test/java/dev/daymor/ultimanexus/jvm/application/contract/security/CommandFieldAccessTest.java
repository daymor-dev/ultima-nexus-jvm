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
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CommandFieldAccess}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CommandFieldAccessTest {

    /** The restricted field every create needs. */
    private static final String SALARY = "salary";

    /** The role admitted to write it. */
    private static final String PAYROLL = "PAYROLL";

    /** The employee each payroll names. */
    private static final String EMPLOYEE = "Jane";

    /** A payroll carrying the salary. */
    private static final Payroll WITH_SALARY = new Payroll(EMPLOYEE, "50000");

    /** A payroll leaving the salary out. */
    private static final Payroll WITHOUT_SALARY = new Payroll(EMPLOYEE, null);

    @Test
    void shouldLetThePrincipalHoldingTheRoleCreateWithTheField() {

        assertThatCode(() -> accessFor(Set.of(PAYROLL)).checkCreate(WITH_SALARY)).doesNotThrowAnyException();
    }

    @Test
    void shouldRefuseTheFieldFromPrincipalWithoutTheRole() {

        assertThatThrownBy(() -> accessFor(Set.of()).checkCreate(WITH_SALARY))
            .isInstanceOf(RestrictedFieldWriteException.class);
        assertThatThrownBy(() -> accessFor(Set.of()).checkReplace(WITH_SALARY))
            .isInstanceOf(RestrictedFieldWriteException.class);
    }

    @Test
    void shouldReportTheMissingFieldOnCreateButKeepItOnReplace() {

        assertThatThrownBy(() -> accessFor(Set.of(PAYROLL)).checkCreate(WITHOUT_SALARY))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(SALARY);
        assertThatCode(() -> accessFor(Set.of()).checkReplace(WITHOUT_SALARY)).doesNotThrowAnyException();
    }

    @Test
    void shouldRefuseRestrictedFieldOfPatchFromPrincipalWithoutTheRole() {

        assertThatThrownBy(() -> accessFor(Set.of()).checkPatch(WITH_SALARY))
            .isInstanceOf(RestrictedFieldWriteException.class);
        assertThatCode(() -> accessFor(Set.of(PAYROLL)).checkPatch(WITH_SALARY)).doesNotThrowAnyException();
    }

    @Test
    void shouldKeepTheFieldPatchLeavesOut() {

        assertThatCode(() -> accessFor(Set.of()).checkPatch(WITHOUT_SALARY)).doesNotThrowAnyException();
    }

    @Test
    void shouldRefuseNothingWhenTheEntityRestrictsNoField() {

        assertThatCode(() -> CommandFieldAccess.<Payroll>none().checkCreate(WITHOUT_SALARY)).doesNotThrowAnyException();
    }

    private static CommandFieldAccess<Payroll> accessFor(final Set<String> roles) {

        return new CommandFieldAccess<>(
            RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite(SALARY, Set.of(PAYROLL), true))),
            CommandFieldAccessTest::salaryOf, roles);
    }

    private static @Nullable Object salaryOf(final Payroll payroll, final String field) {

        if (SALARY.equals(field)) {

            return payroll.salary();
        }
        return null;
    }

    /**
     * A payroll as a command carries it.
     *
     * @param employeeName the employee the payroll names.
     * @param salary       the salary, {@code null} when the command leaves it out.
     */
    private record Payroll(String employeeName, @Nullable String salary) {}
}
