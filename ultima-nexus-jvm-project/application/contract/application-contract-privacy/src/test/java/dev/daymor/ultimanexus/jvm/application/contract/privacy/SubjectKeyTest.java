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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SubjectKey}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SubjectKeyTest {

    /** The component name reported when the material is rejected. */
    private static final String MATERIAL_FIELD = "material";

    /** Key material long enough to stand in for a real key. */
    private static final byte[] MATERIAL = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);

    @Test
    void shouldReportTheMaterialLength() {

        final SubjectKey key = SubjectKey.of(MATERIAL);

        assertThat(key.length()).isEqualTo(MATERIAL.length);
    }

    @Test
    void shouldNotBeAffectedByLaterMutationOfTheSourceArray() {

        final byte[] source = MATERIAL.clone();
        final SubjectKey key = SubjectKey.of(source);

        Arrays.fill(source, (byte) 0);

        assertThat(key.material()).isEqualTo(MATERIAL);
    }

    @Test
    void shouldNotBeAffectedByCallerClearingTheReturnedMaterial() {

        final SubjectKey key = SubjectKey.of(MATERIAL);

        final byte[] borrowed = key.material();
        Arrays.fill(borrowed, (byte) 0);

        assertThat(key.material()).isEqualTo(MATERIAL);
    }

    @Test
    void shouldNotRenderTheMaterialWhenDescribed() {

        final SubjectKey key = SubjectKey.of(MATERIAL);

        assertThat(key.toString()).doesNotContain("0123456789abcdef").contains(String.valueOf(MATERIAL.length));
    }

    @Test
    void shouldRejectEmptyMaterial() {

        assertThatThrownBy(() -> SubjectKey.of(new byte[0])).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(MATERIAL_FIELD);
    }

    @Test
    void shouldRejectNullMaterial() {

        assertThatThrownBy(() -> SubjectKey.of(null)).isInstanceOf(NullPointerException.class)
            .hasMessage(MATERIAL_FIELD);
    }
}
