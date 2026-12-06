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

package dev.daymor.ultimanexus.jvm.example.spring.crud.securitygroup;

import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;
import dev.daymor.ultimanexus.jvm.annotation.JsonColumn;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.annotation.Masked;

/**
 * Profile entity adding value masking to the security group.
 *
 * <p>
 * {@link Masked} redacts the {@code apiKey} to its last four characters in the
 * generated {@code toString}, so a sensitive value never leaks into logs — a
 * masking concern distinct from the role-based field access on {@code Payroll},
 * shown here composing in the same app.
 * </p>
 *
 * {@snippet :
 *
 * Profile profile = new Profile(null, "jane", "secret-key-1234", Map.of(), Map.of());
 * }
 *
 * @param  id          The unique identifier.
 * @param  username    The profile username (non-nullable).
 * @param  apiKey      The API key — masked to its last four characters in toString.
 * @param  attributes  Free-form attributes stored as a JSON column.
 * @param  preferences User preferences stored as a JSON column.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
@GenerateEntity
public record Profile(
    @Nullable UUID id, String username, @Masked(strategy = MaskStrategy.LAST_FOUR) String apiKey,
    Map<String, Object> attributes, @JsonColumn Map<String, String> preferences) {}
