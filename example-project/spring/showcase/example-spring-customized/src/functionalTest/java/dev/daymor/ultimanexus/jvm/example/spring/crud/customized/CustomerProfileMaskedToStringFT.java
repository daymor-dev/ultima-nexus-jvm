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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end check that the generated {@code CustomerProfileEntity}
 * {@code toString} honours {@code @Masked}: the {@code apiKey}
 * component carries {@code @Masked(strategy = LAST_FOUR)}, so the
 * rendered string exposes only the trailing four characters while
 * unrestricted components render verbatim and the JSON {@code Map}
 * components are summarised by size rather than dumped.
 *
 * <p>
 * This exercises the framework's safe-by-default {@code toString}
 * generation against real generated code — the kind of leak that
 * Java's canonical record {@code toString} would otherwise allow
 * straight into a log line.
 * </p>
 *
 * <p>
 * This stays hand-written rather than generated: the asserted render
 * ({@code apiKey=***CDEF}) is the exact mask of an application-chosen key
 * value, which the generator cannot compute. The masking logic itself is
 * also unit-tested at source ({@code ToStringMethodBuilderTest},
 * {@code MaskFunctionTest}, {@code MaskStrategyTest}).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CustomerProfileMaskedToStringFT {

    /** Sensitive credential whose tail four characters survive masking. */
    private static final String API_KEY = "sk-live-0123456789ABCDEF";

    /** Username rendered verbatim. */
    private static final String USERNAME = "ada";

    @Test
    void shouldMaskApiKeyAndSummariseJsonMapsInGeneratedToString() {

        final CustomerProfileEntity profile = CustomerProfileEntity.builder()
            .id(UUID.fromString("00000000-0000-0000-0000-000000000009"))
            .username(USERNAME)
            .apiKey(API_KEY)
            .attributes(Map.of("tier", "gold", "region", "eu"))
            .preferences(Map.of("theme", "dark"))
            .build();

        final String rendered = profile.toString();

        assertThat(rendered).startsWith("CustomerProfileEntity(")
            .contains("username=ada")
            .contains("apiKey=***CDEF")
            .doesNotContain(API_KEY)
            .contains("attributes=[size=2]")
            .contains("preferences=[size=1]");
    }
}
