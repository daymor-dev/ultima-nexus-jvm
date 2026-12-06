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

package dev.daymor.ultimanexus.jvm.application.contract.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

/**
 * {@link ConfigSourcePort} reading from a properties file or an in-memory
 * map.
 *
 * <p>
 * The file-based half of the vendor-free sources. A Kubernetes ConfigMap
 * mounted as a volume appears to the application as exactly this — a
 * properties file on a path — so an application on any JVM stack reads
 * centralized configuration from a mounted ConfigMap without a framework
 * involved.
 * </p>
 *
 * <p>
 * The file is read once at construction rather than on each lookup. A
 * configuration read is on the hot path of whatever it configures, and a
 * per-lookup file read would turn a settings read into disk I/O; a mounted
 * ConfigMap that changes also normally restarts the pod, so re-reading would
 * buy little.
 * </p>
 *
 * {@snippet :
 *
 * ConfigSourcePort config = PropertiesConfigSource.ofFile(Path.of("/etc/config/application.properties"));
 *
 * String url = config.require("ultima-nexus.http.services.billing.base-url");
 * }
 *
 * @author Malcolm Rozé
 * @see    ConfigSourcePort
 * @since  0.9.0
 */
public final class PropertiesConfigSource implements ConfigSourcePort {

    /** The configuration entries this source answers from. */
    private final Map<String, String> entries;

    /**
     * Creates a source over the given entries.
     *
     * @param values the configuration entries, never {@code null}.
     */
    public PropertiesConfigSource(final Map<String, String> values) {

        Objects.requireNonNull(values, "values");
        this.entries = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    /**
     * Creates a source over a properties file, reading it once.
     *
     * @param  file                 the properties file to read.
     * @return                      the source over the file's entries.
     * @throws UncheckedIOException when the file cannot be read.
     */
    public static PropertiesConfigSource ofFile(final Path file) {

        Objects.requireNonNull(file, "file");

        try (InputStream stream = Files.newInputStream(file)) {

            return new PropertiesConfigSource(load(stream));
        } catch (final IOException exception) {

            throw new UncheckedIOException("Failed to read the configuration file '" + file + "'", exception);
        }
    }

    /**
     * Creates a source over a properties stream, reading it once.
     *
     * @param  stream               the properties stream to read; the caller
     *                              retains ownership and closes it.
     * @return                      the source over the stream's entries.
     * @throws UncheckedIOException when the stream cannot be read.
     */
    public static PropertiesConfigSource ofStream(final InputStream stream) {

        Objects.requireNonNull(stream, "stream");

        try {

            return new PropertiesConfigSource(load(stream));
        } catch (final IOException exception) {

            throw new UncheckedIOException("Failed to read the configuration stream", exception);
        }
    }

    @Override
    public Optional<String> get(final String key) {

        Objects.requireNonNull(key, "key");
        return Optional.ofNullable(entries.get(key));
    }

    private static Map<String, String> load(final InputStream stream) throws IOException {

        final Properties properties = new Properties();
        properties.load(stream);
        final Map<String, String> values = new LinkedHashMap<>(properties.size());
        properties.stringPropertyNames().forEach(name -> values.put(name, properties.getProperty(name)));
        return values;
    }
}
