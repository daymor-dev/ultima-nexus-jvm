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

package dev.daymor.ultimanexus.jvm.infrastructure.featureflag.store;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FlagStoreSchema}: the statement is idempotent, and it is the one the stores run.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FlagStoreSchemaTest {

    @Test
    void shouldCreateTheTableOnlyWhenItIsMissing() {

        assertThat(FlagStoreSchema.createTable())
            .startsWith("CREATE TABLE IF NOT EXISTS feature_flag_override (name VARCHAR(200) PRIMARY KEY");
    }

    @Test
    void shouldBeTheStatementBothStoresRun() {

        assertThat(FlagStoreSql.CREATE_TABLE).isEqualTo(FlagStoreSchema.createTable());
    }

    @Test
    void shouldRenderTheScriptEndedBySemicolon() {

        assertThat(FlagStoreSchema.script()).isEqualTo(FlagStoreSchema.createTable() + ";\n");
    }
}
