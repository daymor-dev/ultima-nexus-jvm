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

import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;
import dev.daymor.ultimanexus.jvm.annotation.JsonColumn;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.annotation.Masked;

/**
 * User profile showcasing the framework's safe-by-default
 * {@code toString} generation against a {@link Masked} credential.
 *
 * <p>
 * The {@code apiKey} component carries {@code @Masked(strategy =
 * LAST_FOUR)}, so the generated {@code CustomerProfileEntity.toString()}
 * renders only its trailing four characters; the JSON {@code Map}
 * components are summarised by size rather than dumped, and
 * unrestricted components render verbatim. This is a white-box property
 * of the generated entity's {@code toString} — it is not observable
 * through the HTTP wire (the API serialises the DTO, not the entity's
 * {@code toString}), so it lives here as a hand-written showcase rather
 * than in the pure-annotation tier where generated tests are the only
 * proof. A {@code @GenerateEntity}-only record cannot host
 * {@code @GenerateTests} (which requires {@code @GenerateStack} or
 * {@code @GenerateApplication}), so the masking proof is hand-written.
 * </p>
 *
 * {@snippet :
 *
 * CustomerProfileEntity profile
 *     = CustomerProfileEntity.builder().username("ada").apiKey("sk-live-0123456789ABCDEF").build();
 * }
 *
 * @param  id          The unique identifier.
 * @param  username    The display name, rendered verbatim.
 * @param  apiKey      A sensitive credential masked in {@code toString}.
 * @param  attributes  An auto-detected JSON map, summarised by size.
 * @param  preferences An explicit {@code @JsonColumn} map, summarised by
 *                     size.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
@GenerateEntity
public record CustomerProfile(
    @Nullable UUID id, String username, @Masked(strategy = MaskStrategy.LAST_FOUR) String apiKey,
    Map<String, Object> attributes, @JsonColumn Map<String, String> preferences) {}
