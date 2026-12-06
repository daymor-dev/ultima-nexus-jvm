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

package dev.daymor.ultimanexus.jvm.processor.common.i18n;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

/**
 * The messages of an application, one table per language, read from its {@code messages_<language>.properties}.
 *
 * <p>
 * The single source of truth for what a multiplatform client says: the same files the server resolves through Spring's
 * {@code MessageSource} are read here, so a translation written once serves the web page and the app. The default
 * language's file ({@code messages.properties}) declares every key; each other file translates some or all of them.
 * </p>
 *
 * {@snippet :
 *
 * final TranslationCatalogue catalogue = TranslationCatalogue.read(Path.of("src/main/resources"), "messages", "en");
 * }
 *
 * @author Malcolm Rozé
 * @see    TranslationAudit
 * @since  0.9.0
 */
public final class TranslationCatalogue {

    /** The file extension of a bundle. */
    private static final String EXTENSION = ".properties";

    /** What follows the basename: an optional language, then the extension. */
    private static final String FILE_SUFFIX = "(?:_([A-Za-z0-9]+(?:_[A-Za-z0-9]+)*))?\\.properties";

    /** The tables by language tag, the default language's included. */
    private final Map<String, Map<String, String>> tables;

    /** The tag of the language the default bundle is written in. */
    private final String original;

    private TranslationCatalogue(final String original, final Map<String, Map<String, String>> tables) {

        this.original = original;
        this.tables = tables;
    }

    /**
     * Builds a catalogue from tables already in memory.
     *
     * @param  defaultTag the tag of the default language.
     * @param  defaults   the default language's messages.
     * @param  languages  the other languages' messages by tag.
     * @return            the catalogue.
     */
    public static TranslationCatalogue of(
        final String defaultTag, final Map<String, String> defaults, final Map<String, Map<String, String>> languages) {

        final Map<String, Map<String, String>> copy = new TreeMap<>();

        languages.forEach((tag, table) -> copy.put(tag, new TreeMap<>(table)));
        copy.put(defaultTag, new TreeMap<>(defaults));

        return new TranslationCatalogue(defaultTag, copy);
    }

    /**
     * Reads every {@code <basename>.properties} and {@code <basename>_<language>.properties} of a directory.
     *
     * <p>
     * Files are UTF-8, as {@code ResourceBundle} reads them since Java 9. A file named for the default language
     * ({@code messages_en.properties} when the default is {@code en}) is merged over the default bundle.
     * </p>
     *
     * @param  directory   where the bundles are.
     * @param  basename    the bundle's name without a language, usually {@code messages}.
     * @param  defaultTag  the tag of the language the default bundle is written in.
     * @return             the catalogue.
     * @throws IOException when the directory or the default bundle is missing, or a file cannot be read.
     */
    public static TranslationCatalogue read(final Path directory, final String basename, final String defaultTag)
        throws IOException {

        final Pattern name = Pattern.compile(Pattern.quote(basename) + FILE_SUFFIX);
        final Map<String, Map<String, String>> tables = new TreeMap<>();
        final List<Path> files = new ArrayList<>();

        try (Stream<Path> listing = Files.list(directory)) {

            listing.sorted().forEach(files::add);
        }

        for (final Path file: files) {

            final Matcher matcher = name.matcher(String.valueOf(file.getFileName()));

            if (matcher.matches()) {

                merge(tables, tagOf(matcher.group(1), defaultTag), load(file));
            }
        }

        if (!tables.containsKey(defaultTag)) {

            throw new IOException("No "
                + basename
                + EXTENSION
                + " in "
                + directory
                + ": the default language's bundle declares every key");
        }

        return new TranslationCatalogue(defaultTag, tables);
    }

    private static String tagOf(final String suffix, final String defaultTag) {

        if (suffix == null) {

            return defaultTag;
        }

        return suffix.replace('_', '-');
    }

    private static
        void merge(final Map<String, Map<String, String>> tables, final String tag, final Map<String, String> loaded) {

        tables.computeIfAbsent(tag, TranslationCatalogue::newTable).putAll(loaded);
    }

    private static Map<String, String> newTable(final String ignored) {

        return new TreeMap<>();
    }

    private static Map<String, String> load(final Path file) throws IOException {

        final Properties properties = new Properties();

        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {

            properties.load(reader);
        }
        final Map<String, String> table = new TreeMap<>();

        properties.stringPropertyNames().forEach(key -> table.put(key, properties.getProperty(key)));

        return table;
    }

    /**
     * The tag of the language the default bundle is written in.
     *
     * @return the tag.
     */
    public String defaultTag() {

        return original;
    }

    /**
     * The tags of the translated languages, sorted, the default language excluded.
     *
     * @return the tags.
     */
    public List<String> languages() {

        final List<String> tags = new ArrayList<>(tables.keySet());

        tags.remove(original);

        return Collections.unmodifiableList(tags);
    }

    /**
     * The keys a language holds, sorted.
     *
     * @param  tag the language.
     * @return     its keys, empty for a language the catalogue does not hold.
     */
    public List<String> keys(final String tag) {

        final Map<String, String> table = tables.get(tag);

        if (table == null) {

            return List.of();
        }

        return List.copyOf(table.keySet());
    }

    /**
     * One message.
     *
     * @param  tag the language.
     * @param  key the key.
     * @return     the message, or {@code null} when the language does not hold the key.
     */
    public @Nullable String message(final String tag, final String key) {

        final Map<String, String> table = tables.get(tag);

        if (table == null) {

            return null;
        }

        return table.get(key);
    }
}
