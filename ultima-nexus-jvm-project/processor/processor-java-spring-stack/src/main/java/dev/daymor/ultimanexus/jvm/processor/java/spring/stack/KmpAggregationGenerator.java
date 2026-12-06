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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

/**
 * Renders the typed vocabulary of an entity's aggregate requests as Kotlin Multiplatform source: one enum of the
 * fields a projection may total, one of the fields a request may group by.
 *
 * <p>
 * The enums are the server's {@code @Aggregatable} and {@code @Groupable} allowlists, so a request built from them
 * names no field the server refuses. The file is written beside the client only when there is a field to name: an
 * entity with neither allowlist offers the row count alone, which needs no vocabulary.
 * </p>
 *
 * {@snippet :
 *
 * KmpAggregationGenerator.of(metadata, queryConfig)
 *     .ifPresent(vocabulary -> output.write(vocabulary.packageName(), vocabulary.fileName(), vocabulary.generate()));
 *
 * // public enum class PlayEventAggregateField(override val wireName: String) : KmpAggregateField {
 * // PLAYED_AT("playedAt")
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpClientGenerator
 * @since  0.9.0
 */
public final class KmpAggregationGenerator {

    /** The suffix naming the enum of the fields a projection may total. */
    private static final String FIELD_SUFFIX = "AggregateField";

    /** The suffix naming the enum of the fields a request may group by. */
    private static final String GROUP_SUFFIX = "GroupField";

    /** The suffix naming the generated file. */
    private static final String FILE_SUFFIX = "Aggregation.kt";

    /** The start of an import line from the client runtime. */
    private static final String IMPORT_PREFIX = "import dev.daymor.ultimanexus.kmp.client.";

    /** The runtime contract the aggregate field enum implements. */
    private static final String FIELD_CONTRACT = "KmpAggregateField";

    /** The runtime contract the group-by field enum implements. */
    private static final String GROUP_CONTRACT = "KmpGroupField";

    /** The entity the vocabulary belongs to. */
    private final EntityMetadata metadata;

    /** The aggregate endpoint the vocabulary names the fields of. */
    private final ClientAggregateSurface surface;

    private KmpAggregationGenerator(final EntityMetadata metadata, final ClientAggregateSurface surface) {

        this.metadata = metadata;
        this.surface = surface;
    }

    /**
     * Returns the generator of an entity's vocabulary, when the entity has one.
     *
     * {@snippet :
     *
     * Optional<KmpAggregationGenerator> vocabulary = KmpAggregationGenerator.of(metadata, queryConfig);
     * }
     *
     * @param  metadata    the entity.
     * @param  queryConfig the entity's query configuration.
     * @return             the generator, or empty when the server serves no aggregate or the entity names no field.
     */
    public static Optional<KmpAggregationGenerator> of(final EntityMetadata metadata, final QueryConfig queryConfig) {

        Objects.requireNonNull(metadata, "metadata");
        Objects.requireNonNull(queryConfig, "queryConfig");
        return ClientAggregateSurface.of(metadata, queryConfig)
            .filter(surface -> !surface.aggregable().isEmpty() || !surface.groupable().isEmpty())
            .map(surface -> new KmpAggregationGenerator(metadata, surface));
    }

    /**
     * Names the enum of the fields an entity lets a projection total.
     *
     * @param  metadata the entity.
     * @return          the enum's simple name.
     */
    static String fieldTypeName(final EntityMetadata metadata) {

        return metadata.entitySimpleName() + FIELD_SUFFIX;
    }

    /**
     * Names the enum of the fields an entity lets a request group by.
     *
     * @param  metadata the entity.
     * @return          the enum's simple name.
     */
    static String groupTypeName(final EntityMetadata metadata) {

        return metadata.entitySimpleName() + GROUP_SUFFIX;
    }

    /**
     * The package the vocabulary is emitted into: the client's own, so the client names it without an import.
     *
     * @return the multiplatform client package.
     */
    public String packageName() {

        return metadata.packageName() + KmpClientGenerator.CLIENT_SUBPACKAGE;
    }

    /**
     * The generated file's name.
     *
     * @return the Kotlin file name, including its extension.
     */
    public String fileName() {

        return metadata.entitySimpleName() + FILE_SUFFIX;
    }

    /**
     * Renders the vocabulary source.
     *
     * @return                       the rendered Kotlin source text.
     * @throws IllegalStateException when two fields of one allowlist would get the same enum constant.
     */
    public String generate() {

        final StringBuilder imports = new StringBuilder();
        final StringBuilder enums = new StringBuilder();

        if (!surface.aggregable().isEmpty()) {

            imports.append(IMPORT_PREFIX).append(FIELD_CONTRACT).append('\n');
            enums.append(enumOf(fieldTypeName(metadata), FIELD_CONTRACT, "an aggregate request may total",
                surface.aggregable()));
        }

        if (!surface.groupable().isEmpty()) {

            imports.append(IMPORT_PREFIX).append(GROUP_CONTRACT).append('\n');
            enums.append(enumOf(groupTypeName(metadata), GROUP_CONTRACT, "an aggregate request may group by",
                surface.groupable()));
        }
        return "package " + packageName() + "\n\n" + imports + enums;
    }

    private String enumOf(final String name, final String contract, final String purpose, final List<String> fields) {

        final List<String> entries = new ArrayList<>(fields.size());

        for (final Map.Entry<String, String> constant: constants(fields).entrySet()) {

            entries.add("    " + constant.getKey() + "(\"" + constant.getValue() + "\")");
        }
        return "\n/**\n * The fields of `"
            + metadata.entitySimpleName()
            + "` "
            + purpose
            + ".\n *\n * Do not edit; regenerated on every build.\n */\npublic enum class "
            + name
            + "(override val wireName: String) : "
            + contract
            + " {\n"
            + String.join(",\n", entries)
            + "\n}\n";
    }

    private Map<String, String> constants(final List<String> fields) {

        final Map<String, String> constants = new LinkedHashMap<>();

        for (final String field: fields) {

            final String constant = NamingConventions.toSnakeCase(field.replace('.', '_')).toUpperCase(Locale.ROOT);
            final String previous = constants.putIfAbsent(constant, field);

            if (previous != null) {

                throw new IllegalStateException("The fields '"
                    + previous
                    + "' and '"
                    + field
                    + "' of "
                    + metadata.entitySimpleName()
                    + " would both be the Kotlin constant "
                    + constant
                    + "; rename one of them.");
            }
        }
        return constants;
    }
}
