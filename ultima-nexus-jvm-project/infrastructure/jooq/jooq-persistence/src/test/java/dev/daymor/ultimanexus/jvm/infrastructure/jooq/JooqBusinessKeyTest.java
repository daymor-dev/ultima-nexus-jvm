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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JooqBusinessKey}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqBusinessKeyTest {

    /** The first key property of a compound key. */
    private static final String REGION = "region";

    /** The second key property of a compound key. */
    private static final String CODE = "code";

    /** The kind property. */
    private static final String KIND = "kind";

    /** The reference property. */
    private static final String REF = "ref";

    /** The column holding the region. */
    private static final Field<String> REGION_COLUMN = DSL.field(DSL.name(REGION), String.class);

    /** The column holding the code. */
    private static final Field<String> CODE_COLUMN = DSL.field(DSL.name(CODE), String.class);

    @Test
    void shouldMatchTheValueOfTheOnlyColumnOfTheKey() {

        assertThat(inlined(JooqBusinessKey.condition("EU", Map.of(REGION, REGION_COLUMN))))
            .isEqualTo("\"region\" = 'EU'");
    }

    @Test
    void shouldMatchEveryColumnOfCompoundKey() {

        final Map<String, Field<String>> columns = new LinkedHashMap<>();
        columns.put(REGION, REGION_COLUMN);
        columns.put(CODE, CODE_COLUMN);

        assertThat(inlined(JooqBusinessKey.condition(Map.of(CODE, "A1", REGION, "EU"), columns)))
            .isEqualTo("(\"region\" = 'EU' and \"code\" = 'A1')");
    }

    @Test
    void shouldBindValueAsTheTypeOfTheColumn() {

        final UUID id = UUID.fromString("7f3c1a52-1f6b-4a0f-9a55-0d6b4e0f0a11");

        assertThat(inlined(JooqBusinessKey.condition(id, Map.of(REF, DSL.field(DSL.name(REF), UUID.class)))))
            .isEqualTo("\"ref\" = cast('" + id + "' as uuid)");
    }

    @Test
    void shouldCompareEnumByItsName() {

        assertThat(inlined(JooqBusinessKey.condition(Kind.GOLD, Map.of(KIND, DSL.field(DSL.name(KIND), String.class)))))
            .isEqualTo("\"kind\" = 'GOLD'");
    }

    @Test
    void shouldRefuseCompoundKeyThatLacksProperty() {

        final Map<String, Field<String>> columns = new LinkedHashMap<>();
        columns.put(REGION, REGION_COLUMN);
        columns.put(CODE, CODE_COLUMN);

        assertThatThrownBy(() -> JooqBusinessKey.condition(Map.of(REGION, "EU"), columns))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(CODE);
    }

    @Test
    void shouldRefuseCompoundKeyThatIsNotMap() {

        final Map<String, Field<String>> columns = new LinkedHashMap<>();
        columns.put(REGION, REGION_COLUMN);
        columns.put(CODE, CODE_COLUMN);

        assertThatThrownBy(() -> JooqBusinessKey.condition("EU", columns)).isInstanceOf(IllegalArgumentException.class);
    }

    private static String inlined(final Condition condition) {

        return DSL.using(SQLDialect.POSTGRES).renderInlined(condition);
    }

    /** An enum a key column may hold. */
    enum Kind {

        /** The kind the tests use. */
        GOLD
    }
}
