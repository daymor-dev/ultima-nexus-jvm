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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * The script creating the tables of the account module.
 *
 * <p>
 * Every statement is idempotent ({@code CREATE ... IF NOT EXISTS}), so a database that already holds the tables takes
 * the script as a no-op. An application that builds its migrations with the framework names the {@code account} id in
 * {@code ultimanexus.migration.frameworkTables} and never copies this text; a test pins the framework's copy to this
 * one.
 * </p>
 *
 * {@snippet :
 *
 * String script = AccountStoreSchema.script();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AccountStoreSchema {

    /** The script inside the jar. */
    private static final String RESOURCE = "account-schema.sql";

    /** Opens a diagnostic about the script. */
    private static final String DIAGNOSTIC = "The script ";

    private AccountStoreSchema() {

        // Not instantiable
    }

    /**
     * The creation script.
     *
     * {@snippet :
     *
     * String script = AccountStoreSchema.script();
     * }
     *
     * @return the statements, each ended by a semicolon, every one safe to run again.
     */
    public static String script() {

        try (InputStream stream = AccountStoreSchema.class.getResourceAsStream(RESOURCE)) {

            if (stream == null) {

                throw new IllegalStateException(DIAGNOSTIC + RESOURCE + " is missing from the jar");
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (final IOException unreadable) {

            throw new UncheckedIOException(DIAGNOSTIC + RESOURCE + " cannot be read", unreadable);
        }
    }
}
