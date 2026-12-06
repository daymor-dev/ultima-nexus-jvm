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

package dev.daymor.ultimanexus.jvm.example.spring.crud.masked;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.annotation.Masked;

/**
 * ApiCredential entity showcasing value masking in isolation.
 *
 * <p>
 * {@link Masked} makes the generator render the {@code secret} field
 * through its {@link MaskStrategy} everywhere the value would otherwise
 * be printed — the generated DTO's {@code toString} shows only the last
 * four characters ({@code secret=***CDEF}) so a full secret never leaks
 * into a log line or an accidental {@code System.out}. The stored and
 * serialised value is untouched; only the string rendering is masked.
 * </p>
 *
 * {@snippet :
 *
 * ApiCredential credential = new ApiCredential(null, "payments-gateway", "sk_live_ABCDEF");
 * }
 *
 * @param  id     The unique identifier.
 * @param  label  A human-readable label for the credential.
 * @param  secret The sensitive secret, masked to its last four characters in {@code toString}.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@GenerateTests
public record ApiCredential(@Nullable UUID id, String label, @Masked(strategy = MaskStrategy.LAST_FOUR) String secret) {

}
