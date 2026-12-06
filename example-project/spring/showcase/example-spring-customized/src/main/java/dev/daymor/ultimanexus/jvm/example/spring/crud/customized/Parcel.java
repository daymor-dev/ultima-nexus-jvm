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

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Demonstrates the {@code @GenerateDto.dtoMapper} escape hatch on a
 * {@link GenerateDtoMode#SINGLE} entity. The framework still emits
 * {@code ParcelModel}, {@code ParcelEntity}, {@code ParcelDto}
 * and the {@code ParcelEntityMapper} (Domain↔Entity bridge); the
 * user supplies {@link ParcelDtoMapperOverride} as the Domain↔DTO
 * bridge and the framework wires it as the {@code dtoMapper} bean
 * without emitting its own {@code ParcelDtoMapper}.
 *
 * <p>
 * The user mapper deliberately uppercases the label on the
 * Domain→DTO direction so the functional test can prove that the
 * user-supplied bean is the one the controller invokes — a generated
 * mapper would preserve the original casing.
 * </p>
 *
 * {@snippet :
 *
 * Parcel parcel = new Parcel(null, "alpha");
 * }
 *
 * @param         id    The unique identifier.
 * @param         label The parcel label (non-nullable).
 * @example.label       product-alpha
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.SINGLE, dtoMapper = ParcelDtoMapperOverride.class)
@Bulk(operations = BulkOperation.SAVE_ALL, filterRequiredPolicy = BulkSafety.OFF)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Parcel(@Nullable UUID id, @NotBlank String label) {

    /** Maximum allowed length of {@link #label()}. */
    public static final int MAX_LABEL_LENGTH = 64;

    /**
     * Domain invariant: the label may not exceed
     * {@link #MAX_LABEL_LENGTH} characters. This contrived rule gives
     * the compact constructor a runtime body so the spec-record lift
     * in the generated {@code ParcelModel} actually fires.
     */
    public Parcel {

        if (label != null && label.length() > MAX_LABEL_LENGTH) {

            throw new IllegalArgumentException("label length must not exceed " + MAX_LABEL_LENGTH);
        }
    }
}
