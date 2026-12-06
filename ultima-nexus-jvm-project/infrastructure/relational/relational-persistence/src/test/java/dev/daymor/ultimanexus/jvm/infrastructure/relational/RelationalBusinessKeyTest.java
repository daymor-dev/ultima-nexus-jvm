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

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RelationalBusinessKey}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalBusinessKeyTest {

    /** The first key property of a compound key. */
    private static final String REGION = "region";

    /** The second key property of a compound key. */
    private static final String CODE = "code";

    @Test
    void shouldMatchTheValueOfTheOnlyPropertyOfTheKey() {

        assertThat(RelationalBusinessKey.criteria("SKU-1", "sku").toString()).isEqualTo("sku = 'SKU-1'");
    }

    @Test
    void shouldMatchEveryPropertyOfCompoundKeyInDeclarationOrder() {

        final Map<String, Object> key = new LinkedHashMap<>();
        key.put(CODE, "A1");
        key.put(REGION, "EU");

        assertThat(RelationalBusinessKey.criteria(key, REGION, CODE).toString())
            .isEqualTo("(region = 'EU') AND (code = 'A1')");
    }

    @Test
    void shouldCompareEnumByItsName() {

        assertThat(RelationalBusinessKey.criteria(Kind.GOLD, "kind").toString()).isEqualTo("kind = 'GOLD'");
    }

    @Test
    void shouldRefuseCompoundKeyThatLacksProperty() {

        assertThatThrownBy(() -> RelationalBusinessKey.criteria(Map.of(REGION, "EU"), REGION, CODE))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(CODE);
    }

    @Test
    void shouldRefuseCompoundKeyThatIsNotMap() {

        assertThatThrownBy(() -> RelationalBusinessKey.criteria("EU", REGION, CODE))
            .isInstanceOf(IllegalArgumentException.class);
    }

    /** An enum a key property may hold. */
    enum Kind {

        /** The kind the tests use. */
        GOLD
    }
}
