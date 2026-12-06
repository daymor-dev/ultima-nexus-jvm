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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import org.junit.jupiter.api.Test;
import org.springframework.data.relational.core.query.Criteria;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RelationalConjunction}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalConjunctionTest {

    /** A column the caller filters on. */
    private static final String REFERENCE = "reference";

    /** The value the caller filters for. */
    private static final String REF_VALUE = "REF-1";

    @Test
    void shouldKeepTheGuardOutsideTheCallerDisjunctionWhenConjoining() {

        final Criteria requested = Criteria.where(REFERENCE).is(REF_VALUE).or("amount").greaterThan(1);

        final Criteria guarded = RelationalConjunction.conjoin(requested, Criteria.where("id").greaterThan(5));

        assertThat(guarded.toString()).isEqualTo("(reference = 'REF-1' OR amount > 1) AND (id > 5)");
    }

    @Test
    void shouldReturnEitherSideAloneWhenTheOtherIsEmpty() {

        final Criteria requested = Criteria.where(REFERENCE).is(REF_VALUE);

        assertThat(RelationalConjunction.conjoin(requested, Criteria.empty())).isSameAs(requested);
        assertThat(RelationalConjunction.conjoin(Criteria.empty(), requested)).isSameAs(requested);
    }
}
