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
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Patch;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.dto.DiscountRequest;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.dto.DiscountResponse;

/**
 * Demonstrates the mixed mode of the
 * {@link GenerateDto} escape hatch on a {@code SPLIT}-mode entity:
 * the user supplies both {@link DiscountRequest} and
 * {@link DiscountResponse} while the framework generates the
 * Domain↔DTO mapper that bridges them to the domain (and the
 * persistence entity + Domain↔Entity mapper as usual).
 *
 * <p>
 * This proves the writer-side skip-emit logic operates per-DTO-slot
 * — supplying request + response does not force the user to also
 * supply other artefacts.
 * </p>
 *
 * {@snippet :
 *
 * Discount discount = new Discount(null, "SAVE10", 10.0);
 * }
 *
 * @param  id      The unique identifier.
 * @param  code    The discount code (non-nullable).
 * @param  percent The discount percent (positive).
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.UPDATE_BY_ID, CrudOperation.PATCH_BY_ID
})
@GenerateDto(request = DiscountRequest.class, response = DiscountResponse.class)
@Patch
@Queryable(hateoas = true)
@Bulk(operations = {
    BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL
}, filterRequiredPolicy = BulkSafety.OFF)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Discount(@Nullable UUID id, @NotBlank String code, @Positive Double percent)
    implements Identifiable<UUID> {

    /** Maximum allowed length of {@link #code()}. */
    public static final int MAX_CODE_LENGTH = 32;

    /** Serialization identifier. */
    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Domain invariant: the code may not exceed
     * {@link #MAX_CODE_LENGTH} characters.
     */
    public Discount {

        if (code != null && code.length() > MAX_CODE_LENGTH) {

            throw new IllegalArgumentException("code length must not exceed " + MAX_CODE_LENGTH);
        }
    }

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }

    /**
     * Returns a new {@link Builder} seeded with this discount's
     * current component values. Required by the generated input
     * adapter when {@code UPDATE_BY_ID} is enabled — it injects the
     * URL path id onto the mapped domain via
     * {@code toBuilder().id(id).build()}.
     *
     * @return a pre-populated builder
     */
    public Builder toBuilder() {

        return new Builder().id(id).code(code).percent(percent);
    }

    /**
     * Hand-written mutable builder for {@link Discount}. Mirrors the
     * Lombok {@code @Builder(toBuilder = true)} shape so the
     * framework's id-injection path on UPDATE_BY_ID works without
     * requiring Lombok on a record source. Fluent setter names
     * intentionally match component names — the canonical builder
     * idiom.
     */
    @SuppressWarnings("PMD.AvoidFieldNameMatchingMethodName")
    public static final class Builder {

        /** The id to assign on {@link #build()}. */
        private @Nullable UUID id;

        /** The code to assign on {@link #build()}. */
        private @Nullable String code;

        /** The percent to assign on {@link #build()}. */
        private @Nullable Double percent;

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
         * Sets the code component.
         *
         * @param  newCode the new code, may be {@code null}
         * @return         this builder, for chaining
         */
        public Builder code(@Nullable final String newCode) {

            this.code = newCode;
            return this;
        }

        /**
         * Sets the percent component.
         *
         * @param  newPercent the new percent, may be {@code null}
         * @return            this builder, for chaining
         */
        public Builder percent(@Nullable final Double newPercent) {

            this.percent = newPercent;
            return this;
        }

        /**
         * Builds a new {@link Discount} from the current builder
         * state.
         *
         * @return a new {@link Discount} instance
         */
        public Discount build() {

            return new Discount(id, code, percent);
        }
    }
}
