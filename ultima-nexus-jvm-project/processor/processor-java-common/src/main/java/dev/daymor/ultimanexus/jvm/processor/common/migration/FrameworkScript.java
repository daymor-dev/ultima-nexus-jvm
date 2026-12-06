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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;

/**
 * One migration script the framework owns: the DDL of a table one of its modules writes through, under the name
 * the script is versioned by.
 *
 * <p>
 * The script is identified by its name and by the checksum of its text. A migration lock records both, so a script
 * a database applied is never silently replaced by a changed text: a table whose shape changes gets a script of its
 * own under a new name, never an edited one.
 * </p>
 *
 * {@snippet :
 *
 * FrameworkScript script = new FrameworkScript("background-jobs", "create_background_job", "CREATE TABLE ...;\n",
 *     Set.of("background_job"));
 *
 * String checksum = script.checksum();
 * }
 *
 * @param  module the identifier of the module whose table the script creates, such as {@code background-jobs}.
 * @param  name   the script's description, such as {@code create_background_job}; part of its file name.
 * @param  sql    the statements, each ended by a semicolon, every one safe to run again.
 * @param  tables the tables the script creates.
 * @param  block  whether the script is one procedural block, whose own semicolons a tool must not split it at.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
record FrameworkScript(String module, String name, String sql, Set<String> tables, boolean block) {

    /** Introduces a checksum in the migration lock. */
    static final String CHECKSUM_PREFIX = "sha256=";

    /** Names the algorithm of a checksum, so a recorded checksum says how it was computed. */
    private static final String ALGORITHM = "SHA-256";

    /**
     * Creates the script with an immutable copy of the tables it creates.
     *
     * @param module the identifier of the module whose table the script creates.
     * @param name   the script's description.
     * @param sql    the statements.
     * @param tables the tables the script creates.
     * @param block  whether the script is one procedural block.
     */
    FrameworkScript {

        tables = Set.copyOf(tables);
    }

    /**
     * Creates a script of plain statements.
     *
     * @param module the identifier of the module whose table the script creates.
     * @param name   the script's description.
     * @param sql    the statements.
     * @param tables the tables the script creates.
     */
    FrameworkScript(final String module, final String name, final String sql, final Set<String> tables) {

        this(module, name, sql, tables, false);
    }

    /**
     * The checksum of the script's text, as the migration lock records it.
     *
     * @return {@code sha256=} followed by the hexadecimal digest of the UTF-8 text.
     */
    String checksum() {

        try {

            final MessageDigest digest = MessageDigest.getInstance(ALGORITHM);

            return CHECKSUM_PREFIX + HexFormat.of().formatHex(digest.digest(sql.getBytes(StandardCharsets.UTF_8)));
        } catch (final NoSuchAlgorithmException unavailable) {

            throw new IllegalStateException(ALGORITHM + " is required of every Java platform", unavailable);
        }
    }
}
