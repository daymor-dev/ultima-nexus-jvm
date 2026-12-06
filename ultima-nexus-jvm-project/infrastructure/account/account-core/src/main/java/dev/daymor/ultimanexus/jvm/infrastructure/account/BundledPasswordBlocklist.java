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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import dev.daymor.ultimanexus.jvm.application.contract.account.PasswordBlocklist;

/**
 * The short list of the most common passwords the module ships.
 *
 * <p>
 * A password is refused when it equals an entry, or contains an entry of six characters or more, whatever its case.
 * The list is a floor, not a ceiling: a password absent from it is not known to be good. An application that holds
 * a breach corpus supplies its own {@link PasswordBlocklist}.
 * </p>
 *
 * {@snippet :
 *
 * PasswordBlocklist blocklist = new BundledPasswordBlocklist();
 *
 * boolean refused = blocklist.blocks("Password123456789");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class BundledPasswordBlocklist implements PasswordBlocklist {

    /** The list inside the jar. */
    private static final String RESOURCE = "common-passwords.txt";

    /** Opens a diagnostic about the list. */
    private static final String LIST = "The password list ";

    /** The shortest entry that also refuses a password containing it. */
    private static final int SUBSTRING_MIN_LENGTH = 6;

    /** The entries, lower-cased. */
    private final Set<String> entries;

    /** The entries long enough to refuse a password containing them. */
    private final Set<String> substrings;

    /** The length of the longest substring entry. */
    private final int longestSubstring;

    /** Loads the bundled list. */
    public BundledPasswordBlocklist() {

        this.entries = load();
        this.substrings = entries.stream()
            .filter(entry -> entry.length() >= SUBSTRING_MIN_LENGTH)
            .collect(Collectors.toUnmodifiableSet());
        this.longestSubstring = substrings.stream().mapToInt(String::length).max().orElse(0);
    }

    @Override
    public boolean blocks(final String candidate) {

        final String normalised = candidate.toLowerCase(Locale.ROOT);

        return entries.contains(normalised) || containsEntry(normalised);
    }

    private boolean containsEntry(final String normalised) {

        final int length = normalised.length();

        for (int start = 0; start + SUBSTRING_MIN_LENGTH <= length; start++) {

            final int lastEnd = Math.min(length, start + longestSubstring);

            for (int end = start + SUBSTRING_MIN_LENGTH; end <= lastEnd; end++) {

                if (substrings.contains(normalised.substring(start, end))) {

                    return true;
                }
            }
        }
        return false;
    }

    private static Set<String> load() {

        try (InputStream stream = BundledPasswordBlocklist.class.getResourceAsStream(RESOURCE)) {

            if (stream == null) {

                throw new IllegalStateException(LIST + RESOURCE + " is missing from the jar");
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8).lines()
                .map(String::strip)
                .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                .map(line -> line.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
        } catch (final IOException unreadable) {

            throw new UncheckedIOException(LIST + RESOURCE + " cannot be read", unreadable);
        }
    }
}
