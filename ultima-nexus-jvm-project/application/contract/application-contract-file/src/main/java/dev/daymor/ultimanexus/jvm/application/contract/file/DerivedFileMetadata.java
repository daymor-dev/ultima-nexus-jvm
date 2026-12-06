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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * The bounds on the metadata a {@link DerivedFile} carries.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class DerivedFileMetadata {

    /** What a metadata key looks like. */
    private static final Pattern KEY
        = Pattern.compile("[A-Za-z][A-Za-z0-9._-]{0," + (DerivedFile.MAX_METADATA_KEY_LENGTH - 1) + "}");

    private DerivedFileMetadata() {

        // Not instantiable
    }

    /**
     * Checks metadata against the bounds.
     *
     * @param  metadata                 what a derivation reported.
     * @throws IllegalArgumentException when an entry is out of bounds.
     */
    static void check(final Map<String, String> metadata) {

        if (metadata.size() > DerivedFile.MAX_METADATA_ENTRIES) {

            throw new IllegalArgumentException("A derived file carries at most "
                + DerivedFile.MAX_METADATA_ENTRIES
                + " metadata entries: "
                + metadata.size());
        }

        for (final Map.Entry<String, String> entry: metadata.entrySet()) {

            if (!KEY.matcher(entry.getKey()).matches()) {

                throw new IllegalArgumentException("A metadata key is letters, digits, '.', '-' and '_', at most "
                    + DerivedFile.MAX_METADATA_KEY_LENGTH
                    + " characters: "
                    + entry.getKey());
            }

            if (entry.getValue().length() > DerivedFile.MAX_METADATA_VALUE_LENGTH
                || entry.getValue().chars().anyMatch(Character::isISOControl)) {

                throw new IllegalArgumentException("The metadata value of '"
                    + entry.getKey()
                    + "' is at most "
                    + DerivedFile.MAX_METADATA_VALUE_LENGTH
                    + " characters without control characters.");
            }
        }
    }
}
