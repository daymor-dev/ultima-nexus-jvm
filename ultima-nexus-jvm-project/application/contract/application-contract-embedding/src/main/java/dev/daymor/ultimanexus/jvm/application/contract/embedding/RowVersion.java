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

package dev.daymor.ultimanexus.jvm.application.contract.embedding;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A live row of a collection and the version of what its text is made of.
 *
 * <p>
 * The version is what the indexer compares with the one stored beside the row's vector: a different version means the
 * text changed and the row is embedded again. Anything that changes whenever the text would change works: an update
 * timestamp, a counter, or a hash of the inputs of the text.
 * </p>
 *
 * {@snippet :
 *
 * RowVersion row = new RowVersion("4f6c1e0a-0d0b-4bfa-9d1e-3f0e2c1b7a55", "2026-11-13T10:15:30Z");
 * }
 *
 * @param  id      the identifier of the row, {@code [A-Za-z0-9._:@-]{1,100}}; it is the vector's identifier.
 * @param  version the version of the row's text, 1 to 100 printable ASCII characters without spaces.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record RowVersion(String id, String version) {

    /** The longest identifier or version. */
    public static final int MAX_LENGTH = 100;

    /** The identifiers a row may have. */
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9._:@-]{1," + MAX_LENGTH + "}");

    /** The versions a row may have. */
    private static final Pattern VERSION = Pattern.compile("[\\x21-\\x7E]{1," + MAX_LENGTH + "}");

    /**
     * Refuses an identifier or a version outside its pattern.
     *
     * @param id      the identifier.
     * @param version the version.
     */
    public RowVersion {

        requireId(id);
        requireVersion(version);
    }

    /**
     * Refuses an identifier outside {@code [A-Za-z0-9._:@-]{1,100}}.
     *
     * {@snippet :
     *
     * String id = RowVersion.requireId(source.idOf(row));
     * }
     *
     * @param  id the identifier.
     * @return    the identifier.
     */
    public static String requireId(final String id) {

        if (!ID.matcher(Objects.requireNonNull(id, "id")).matches()) {

            throw new IllegalArgumentException("A row identifier must match [A-Za-z0-9._:@-]{1,100}.");
        }
        return id;
    }

    /**
     * Refuses a version that is empty, longer than 100 characters or holds a space or a non-ASCII character.
     *
     * {@snippet :
     *
     * String version = RowVersion.requireVersion(source.versionOf(row));
     * }
     *
     * @param  version the version.
     * @return         the version.
     */
    public static String requireVersion(final String version) {

        if (!VERSION.matcher(Objects.requireNonNull(version, "version")).matches()) {

            throw new IllegalArgumentException(
                "A row version must be 1 to 100 printable ASCII characters without spaces.");
        }
        return version;
    }
}
