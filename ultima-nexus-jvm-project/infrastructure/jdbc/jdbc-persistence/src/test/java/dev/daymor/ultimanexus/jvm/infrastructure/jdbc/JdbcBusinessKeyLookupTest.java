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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willReturn;

/**
 * Unit tests for {@link JdbcBusinessKeyLookup}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JdbcBusinessKeyLookupTest {

    /** The key property. */
    private static final String SKU = "sku";

    /** The first property of the compound key. */
    private static final String REGION = "region";

    /** The key a caller looks up. */
    private static final String KEY = "S-1";

    /** The blocking Spring Data JDBC entry point. */
    @Mock
    private JdbcAggregateOperations operations;

    /** Captures the query handed to Spring Data. */
    @Captor
    private ArgumentCaptor<Query> queryCaptor;

    @Test
    void shouldJoinKeyRestrictionAndStandingCriteriaWhenFindingRow() {

        final SkuRow row = new SkuRow();
        willReturn(Optional.of(row)).given(operations).findOne(any(Query.class), eq(SkuRow.class));

        final Optional<SkuRow> found
            = new JdbcBusinessKeyLookup<>(operations, SkuRow.class, JdbcSoftDelete.visible(), SKU).find(KEY,
                Criteria.where("owner").is("alice"));

        assertThat(found).containsSame(row);
        then(operations).should().findOne(queryCaptor.capture(), eq(SkuRow.class));
        assertThat(queryCaptor.getValue().getCriteria().orElseThrow().toString())
            .isEqualTo("((sku = 'S-1') AND (owner = 'alice')) AND (deleted IS FALSE)");
    }

    @Test
    void shouldQueryTheKeyAloneWhenNothingRestrictsTheEntity() {

        willReturn(Optional.empty()).given(operations).findOne(any(Query.class), eq(SkuRow.class));

        assertThat(new JdbcBusinessKeyLookup<>(operations, SkuRow.class, Criteria.empty(), SKU).find(KEY)).isEmpty();
        then(operations).should().findOne(queryCaptor.capture(), eq(SkuRow.class));
        assertThat(queryCaptor.getValue().getCriteria().orElseThrow().toString()).isEqualTo("sku = 'S-1'");
    }

    @Test
    void shouldMatchEveryPropertyOfCompoundKey() {

        willReturn(Optional.empty()).given(operations).findOne(any(Query.class), eq(SkuRow.class));

        new JdbcBusinessKeyLookup<>(operations, SkuRow.class, Criteria.empty(), REGION, SKU)
            .find(Map.of(REGION, "EU", SKU, KEY));

        then(operations).should().findOne(queryCaptor.capture(), eq(SkuRow.class));
        assertThat(queryCaptor.getValue().getCriteria().orElseThrow().toString())
            .isEqualTo("(region = 'EU') AND (sku = 'S-1')");
    }

    /** The entity the lookup reads. */
    private static final class SkuRow {

    }
}
