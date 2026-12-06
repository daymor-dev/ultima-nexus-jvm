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

/**
 * The statements both flag stores run, so the blocking and the reactive store
 * agree on the table.
 *
 * {@snippet :
 *
 * String ddl = FlagStoreSql.CREATE_TABLE;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FlagStoreSql {

    /** Creates the override table when it is missing. */
    static final String CREATE_TABLE = FlagStoreSchema.createTable();

    /** Stores an override, replacing the flag's earlier one. */
    static final String UPSERT = "INSERT INTO feature_flag_override (name, enabled, updated_at) "
        + "VALUES (:name, :enabled, now()) "
        + "ON CONFLICT (name) DO UPDATE SET enabled = :enabled, updated_at = now()";

    /** Removes a flag's override. */
    static final String DELETE = "DELETE FROM feature_flag_override WHERE name = :name";

    /** Reads every override. */
    static final String SELECT_ALL = "SELECT name, enabled FROM feature_flag_override";

    /** The bind and column name of the flag. */
    static final String NAME = "name";

    /** The bind and column name of the state. */
    static final String ENABLED = "enabled";

    private FlagStoreSql() {

        // Not instantiable
    }
}
