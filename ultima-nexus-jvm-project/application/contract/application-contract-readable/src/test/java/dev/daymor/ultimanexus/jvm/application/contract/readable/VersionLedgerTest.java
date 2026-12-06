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

package dev.daymor.ultimanexus.jvm.application.contract.readable;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link VersionLedger}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VersionLedgerTest {

    /** A version to record. */
    private static final long RECORDED = 7L;

    @Test
    void shouldReturnTheVersionRecordedForTheSameInstance() {

        final Object row = new Object();

        VersionLedger.record(row, RECORDED);

        assertThat(VersionLedger.versionOf(row)).isEqualTo(RECORDED);
    }

    @Test
    void shouldKeepTwoEqualInstancesApartBecauseEachRequestSeesItsOwnVersion() {

        final List<String> first = new ArrayList<>(List.of("row"));
        final List<String> second = new ArrayList<>(List.of("row"));

        VersionLedger.record(first, 1L);
        VersionLedger.record(second, 2L);

        assertThat(VersionLedger.versionOf(first)).isEqualTo(1L);
        assertThat(VersionLedger.versionOf(second)).isEqualTo(2L);
    }

    @Test
    void shouldAnswerNullForAnInstanceItNeverSaw() {

        assertThat(VersionLedger.versionOf(new Object())).isNull();
        assertThat(VersionLedger.versionOf(null)).isNull();
    }

    @Test
    void shouldHandBackTheInstanceSoItWrapsMappingExpressions() {

        final Object row = new Object();

        assertThat(VersionLedger.record(row, null)).isSameAs(row);
        assertThat(VersionLedger.versionOf(row)).as("a row without a version records nothing").isNull();
    }
}
