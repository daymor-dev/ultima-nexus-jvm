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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * The package holding the jOOQ code generator's {@code Tables} class.
 *
 * <p>
 * A generated jOOQ adapter is written against {@code Tables.*}, which
 * the jOOQ code generator emits into a package the build chooses. The
 * generator and the build must therefore agree on that package, and the
 * build is the half that decides it — so it states the package through
 * the {@value #OPTION} processor option rather than leaving the
 * generator to guess.
 * </p>
 *
 * <p>
 * When the option is absent the generator falls back to its
 * conventional {@code <entity package>.jooq}, which keeps a build that
 * sets neither side working.
 * </p>
 *
 * {@snippet :
 *
 * ClassName tables = JooqTablesPackage.tablesClass(processingEnv.getOptions(), metadata.packageName());
 * }
 *
 * @author Malcolm Rozé
 * @see    DefaultPersistence
 * @since  0.9.0
 */
public final class JooqTablesPackage {

    /** The processor option naming the generated {@code Tables} package. */
    public static final String OPTION = "ultimanexus.jooq.tables.package";

    /** The package suffix the conventional fallback appends. */
    private static final String CONVENTIONAL_SUFFIX = ".jooq";

    private JooqTablesPackage() {

        // Not instantiable
    }

    /**
     * Resolves the package holding the generated {@code Tables} class,
     * falling back to {@code <entityPackage>.jooq} when the build names
     * none.
     *
     * @param  options       the processor options.
     * @param  entityPackage the package of the entity being generated.
     * @return               the resolved package name, never
     *                       {@code null}.
     */
    public static String resolve(final Map<String, String> options, final String entityPackage) {

        final @Nullable String configured = options.get(OPTION);

        if (configured == null || configured.isBlank()) {

            return entityPackage + CONVENTIONAL_SUFFIX;
        }
        return configured.trim();
    }
}
