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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.io.Serial;
import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.RestrictedField;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Composite proof entity exercising the full {@code @Secured} +
 * {@code @RestrictedField} matrix in {@code SPLIT} DTO mode.
 *
 * <p>
 * Combines four authorisation concerns onto a single domain shape so
 * one functional-test suite can pin every interaction:
 * </p>
 * <ul>
 * <li>URL-layer authorisation: {@code readRoles = "USER"} +
 * {@code writeRoles = "ADMIN"} + {@code deleteRoles = "ADMIN"}
 * (defaults from writeRoles).</li>
 * <li>Field read masking: the {@code bankAccount} field uses
 * {@link MaskStrategy#LAST_FOUR} for principals lacking the
 * {@code FINANCE} role.</li>
 * <li>Field write guard: the {@code basePay} field rejects writes
 * (HTTP 403) from principals lacking the {@code PAYROLL} role
 * while remaining readable by any authenticated principal.</li>
 * <li>Read-only sensitive field: the {@code performanceRating}
 * field is read-restricted to the {@code MANAGER} role with the
 * default {@code EXCLUDE} strategy — unauthorised reads omit the
 * field from the response body entirely.</li>
 * </ul>
 *
 * <p>
 * Sibling to {@link Payroll} (which exercises the same matrix in
 * {@code SINGLE} mode). Together the two entities prove the
 * authorisation surface composes uniformly across both DTO modes.
 * </p>
 *
 * {@snippet :
 *
 * EmployeeSalary salary
 *     = new EmployeeSalary(null, "Ada Lovelace", new BigDecimal("80000.00"), "1234567890", "Exceeds expectations");
 * }
 *
 * @param  id                The unique identifier.
 * @param  employeeName      Non-restricted employee name.
 * @param  basePay           Base salary, write-restricted to
 *                           {@code PAYROLL}, readable by any
 *                           authenticated principal.
 * @param  bankAccount       Bank account identifier, masked with
 *                           {@link MaskStrategy#LAST_FOUR} for any
 *                           principal lacking the {@code FINANCE}
 *                           role.
 * @param  performanceRating Free-text rating, read-restricted to
 *                           {@code MANAGER} with the default
 *                           {@code EXCLUDE} strategy — unauthorised
 *                           reads receive the response body without
 *                           the field at all.
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.UPDATE_BY_ID,
    CrudOperation.DELETE_BY_ID
})
@Queryable(filterable = true)
@Secured(readRoles = "USER", writeRoles = "ADMIN", fieldAccess = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record EmployeeSalary(
    @Nullable UUID id, @NotBlank String employeeName,
    @RestrictedField(roles = "PAYROLL", onRead = false) @Positive BigDecimal basePay,
    @RestrictedField(roles = "FINANCE", onWrite = false, mask = MaskStrategy.LAST_FOUR) String bankAccount,
    @RestrictedField(roles = "MANAGER", onWrite = false) @Nullable String performanceRating)
    implements Identifiable<UUID> {

    /** Serialization identifier. */
    @Serial
    private static final long serialVersionUID = 1L;

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }

    /**
     * Returns a new {@link Builder} seeded with this entity's
     * current component values. Required by the generated input
     * adapter when {@code UPDATE_BY_ID} is enabled — it injects the
     * URL path id onto the mapped domain via
     * {@code toBuilder().id(id).build()}.
     *
     * @return a pre-populated builder
     */
    public Builder toBuilder() {

        return new Builder().id(id)
            .employeeName(employeeName)
            .basePay(basePay)
            .bankAccount(bankAccount)
            .performanceRating(performanceRating);
    }

    /**
     * Hand-written mutable builder for {@link EmployeeSalary}.
     * Mirrors the Lombok {@code @Builder(toBuilder = true)} shape
     * so the framework's id-injection path on
     * {@code UPDATE_BY_ID} works without requiring Lombok on a
     * record source. Fluent setter names intentionally match
     * component names — the canonical builder idiom.
     */
    @SuppressWarnings("PMD.AvoidFieldNameMatchingMethodName")
    public static final class Builder {

        /** The id to assign on {@link #build()}. */
        private @Nullable UUID id;

        /** The employee name to assign on {@link #build()}. */
        private @Nullable String employeeName;

        /** The base pay to assign on {@link #build()}. */
        private @Nullable BigDecimal basePay;

        /** The bank account to assign on {@link #build()}. */
        private @Nullable String bankAccount;

        /** The performance rating to assign on {@link #build()}. */
        private @Nullable String performanceRating;

        /**
         * Sets the id component.
         *
         * @param  newId the new id, may be {@code null}
         * @return       this builder, for chaining
         */
        public Builder id(@Nullable final UUID newId) {

            this.id = newId;
            return this;
        }

        /**
         * Sets the employee name component.
         *
         * @param  newEmployeeName the new employee name, may be {@code null}
         * @return                 this builder, for chaining
         */
        public Builder employeeName(@Nullable final String newEmployeeName) {

            this.employeeName = newEmployeeName;
            return this;
        }

        /**
         * Sets the base pay component.
         *
         * @param  newBasePay the new base pay, may be {@code null}
         * @return            this builder, for chaining
         */
        public Builder basePay(@Nullable final BigDecimal newBasePay) {

            this.basePay = newBasePay;
            return this;
        }

        /**
         * Sets the bank account component.
         *
         * @param  newBankAccount the new bank account, may be {@code null}
         * @return                this builder, for chaining
         */
        public Builder bankAccount(@Nullable final String newBankAccount) {

            this.bankAccount = newBankAccount;
            return this;
        }

        /**
         * Sets the performance rating component.
         *
         * @param  newPerformanceRating the new performance rating, may be {@code null}
         * @return                      this builder, for chaining
         */
        public Builder performanceRating(@Nullable final String newPerformanceRating) {

            this.performanceRating = newPerformanceRating;
            return this;
        }

        /**
         * Builds a new {@link EmployeeSalary} from the current
         * builder state.
         *
         * <p>
         * The builder tolerates partial state because the framework
         * uses it mid-pipeline to stamp the URL id onto an update
         * request before the persistence layer merges the omitted
         * fields from the stored row. Required-field enforcement lives
         * on the request contract ({@code @NotBlank employeeName}) and
         * the persisted column definitions, not on this builder.
         * </p>
         *
         * @return a new {@link EmployeeSalary} instance
         */
        public EmployeeSalary build() {

            return new EmployeeSalary(id, employeeName, basePay, bankAccount, performanceRating);
        }
    }
}
