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

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves an entity's {@code @GenerateMigration} annotation into a
 * backend-neutral {@link MigrationDirective}.
 *
 * <p>
 * The reader maps the annotation's {@code Provider} member onto the
 * framework's own {@link MigrationProvider} (treating {@code DEFAULT} as
 * "inherit the build-level provider", i.e. a {@code null} override) and
 * touches no Flyway or Liquibase type, so it stays within the
 * {@code processor-java-common} layering contract. An entity with no
 * {@code @GenerateMigration} resolves to {@link MigrationDirective#defaults()}.
 * </p>
 *
 * {@snippet :
 *
 * MigrationDirective directive = MigrationDirectiveReader.resolve(type);
 *
 * boolean emit = directive.enabled();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MigrationDirectiveReader {

    /** The {@code @GenerateMigration} annotation FQN. */
    private static final String GENERATE_MIGRATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateMigration";

    /** The {@code enabled} attribute name. */
    private static final String ENABLED_ATTR = "enabled";

    /** The {@code provider} attribute name. */
    private static final String PROVIDER_ATTR = "provider";

    /** The {@code version} attribute name. */
    private static final String VERSION_ATTR = "version";

    /** The {@code schema} attribute name. */
    private static final String SCHEMA_ATTR = "schema";

    /** The {@code tableOptions} attribute name. */
    private static final String TABLE_OPTIONS_ATTR = "tableOptions";

    /** The {@code retiredColumns} attribute name. */
    private static final String RETIRED_COLUMNS_ATTR = "retiredColumns";

    /** The {@code Provider.DEFAULT} token meaning "inherit build-level". */
    private static final String PROVIDER_DEFAULT = "DEFAULT";

    /** The {@code Provider.LIQUIBASE} token. */
    private static final String PROVIDER_LIQUIBASE = "LIQUIBASE";

    private MigrationDirectiveReader() {

        // Not instantiable
    }

    /**
     * Resolves the migration directive for an entity type, returning
     * the inherit-everything defaults when no {@code @GenerateMigration}
     * is present.
     *
     * @param  type the source entity type, possibly carrying
     *              {@code @GenerateMigration}
     * @return      the resolved directive, never {@code null}
     */
    public static MigrationDirective resolve(final SourceType type) {

        return type.annotation(GENERATE_MIGRATION_FQN)
            .map(MigrationDirectiveReader::fromAnnotation)
            .orElseGet(MigrationDirective::defaults);
    }

    private static MigrationDirective fromAnnotation(final SourceAnnotation annotation) {

        final boolean enabled = annotation.booleanValue(ENABLED_ATTR).orElse(true);
        final MigrationProvider provider = providerAttribute(annotation);
        final String version = annotation.stringValue(VERSION_ATTR).orElse("");
        final String schema = annotation.stringValue(SCHEMA_ATTR).orElse("");
        final List<String> tableOptions = annotation.stringArrayValue(TABLE_OPTIONS_ATTR);
        final List<ColumnRetirementSpec> retired = annotation.annotationArrayValue(RETIRED_COLUMNS_ATTR)
            .stream()
            .map(column -> new ColumnRetirementSpec(column.stringValue("name").orElse(""),
                column.stringValue("unusedWhen").orElse("")))
            .toList();
        return new MigrationDirective(enabled, provider, version, schema, tableOptions, retired);
    }

    @Nullable
    private static MigrationProvider providerAttribute(final SourceAnnotation annotation) {

        final Optional<String> declared = annotation.enumValue(PROVIDER_ATTR);

        if (declared.isEmpty()) {

            return null;
        }
        final String token = declared.get().toUpperCase(Locale.ROOT);

        if (isDefaultToken(token)) {

            return null;
        }
        return resolveExplicitProvider(token);
    }

    private static boolean isDefaultToken(final String token) {

        return PROVIDER_DEFAULT.equals(token) || token.endsWith('.' + PROVIDER_DEFAULT);
    }

    private static MigrationProvider resolveExplicitProvider(final String token) {

        if (token.endsWith(PROVIDER_LIQUIBASE)) {

            return MigrationProvider.LIQUIBASE;
        }
        return MigrationProvider.FLYWAY;
    }
}
