/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link KmpAggregationGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpAggregationGeneratorTest {

    /** The enum of the aggregable fields. */
    private static final String FIELD_ENUM = "public enum class PlayAggregateField";

    /** The enum of the groupable fields. */
    private static final String GROUP_ENUM = "public enum class PlayGroupField";

    @Test
    void shouldNameEachAllowlistedFieldAsConstantCarryingItsWireName() {

        final String source = generator(AggregateFixtures.aggregated()).generate();

        assertThat(source).contains("package com.example.history.client.kmp\n")
            .contains(
                FIELD_ENUM + "(override val wireName: String) : KmpAggregateField {\n    PLAYED_AT(\"playedAt\")\n}")
            .contains(GROUP_ENUM + "(override val wireName: String) : KmpGroupField {\n    TRACK(\"track\")\n}")
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpAggregateField\n")
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpGroupField\n");
    }

    @Test
    void shouldLandBesideTheClientSoTheClientNamesItWithoutAnImport() {

        final KmpAggregationGenerator generator = generator(AggregateFixtures.aggregated());

        assertThat(generator.packageName()).isEqualTo("com.example.history.client.kmp");
        assertThat(generator.fileName()).isEqualTo("PlayAggregation.kt");
    }

    @Test
    void shouldOmitTheEnumOfAnEmptyAllowlist() {

        final String source
            = generator(AggregateFixtures.aggregated(Set.of(), Set.of(AggregateFixtures.TRACK))).generate();

        assertThat(source).contains(GROUP_ENUM).doesNotContain(FIELD_ENUM).doesNotContain("KmpAggregateField");
    }

    @Test
    void shouldWriteNoVocabularyWhenThereIsNoFieldToName() {

        assertThat(KmpAggregationGenerator.of(AggregateFixtures.play(CrudOperationSet.all()), QueryConfig.disabled()))
            .isEmpty();
        assertThat(
            KmpAggregationGenerator.of(AggregateFixtures.play(CrudOperationSet.of("FIND_ALL")), QueryConfig.disabled()))
            .isEmpty();
    }

    @Test
    void shouldRefuseTwoFieldsThatWouldBeTheSameConstant() {

        final KmpAggregationGenerator generator
            = generator(AggregateFixtures.aggregated(Set.of("playedAt", "played_at"), Set.of()));

        assertThatThrownBy(generator::generate).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("PLAYED_AT");
    }

    private static KmpAggregationGenerator generator(final QueryConfig queryConfig) {

        final Optional<KmpAggregationGenerator> generator
            = KmpAggregationGenerator.of(AggregateFixtures.play(), queryConfig);

        assertThat(generator).isPresent();
        return generator.orElseThrow();
    }
}
