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
 * The idempotent statement creating the {@code feature_flag_override} table both flag stores read and write.
 *
 * <p>
 * An application whose annotation processor is told to include the table in the generated migration
 * ({@code -Aultimanexus.migration.frameworkTables=feature-flags}) never copies it: the generated chain creates the
 * table, and the application sets {@code store.initialize-schema=false}. The statement stays reachable as text for
 * an application that provisions its schema some other way.
 * </p>
 *
 * {@snippet :
 *
 * String statement = FlagStoreSchema.createTable();
 *
 * String script = FlagStoreSchema.script();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FlagStoreSchema {

    /** Creates the override table when it is missing. */
    private static final String CREATE_TABLE = "CREATE TABLE IF NOT EXISTS feature_flag_override ("
        + "name VARCHAR(200) PRIMARY KEY, enabled BOOLEAN NOT NULL, updated_at TIMESTAMP NOT NULL)";

    private FlagStoreSchema() {

        // Not instantiable
    }

    /**
     * The statement creating the override table.
     *
     * @return the statement, without a terminator, safe to run again.
     */
    public static String createTable() {

        return CREATE_TABLE;
    }

    /**
     * The statement as a SQL script, ended by a semicolon.
     *
     * @return the script.
     */
    public static String script() {

        return CREATE_TABLE + ";\n";
    }
}
