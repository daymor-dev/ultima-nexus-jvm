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
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * The script creating the pgvector extension, the embedding table and its index, shaped by the build's
 * {@code ultimanexus.migration.pgvector.*} options.
 *
 * <p>
 * The text is the one the pgvector store runs itself; a test compares the two for every distance and index type.
 * </p>
 *
 * {@snippet :
 *
 * List<String> problems = new ArrayList<>();
 *
 * FrameworkScript script = PgVectorScript.of(options, problems);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PgVectorScript {

    /** The processor option naming the table; {@value #DEFAULT_TABLE} when absent. */
    static final String TABLE_OPTION = "ultimanexus.migration.pgvector.table";

    /** The processor option giving the dimension; required. */
    static final String DIMENSION_OPTION = "ultimanexus.migration.pgvector.dimension";

    /** The processor option naming the distance; {@code cosine} when absent. */
    static final String METRIC_OPTION = "ultimanexus.migration.pgvector.metric";

    /** The processor option naming the index; {@code hnsw} when absent. */
    static final String INDEX_OPTION = "ultimanexus.migration.pgvector.index";

    /** The table when the option names none. */
    private static final String DEFAULT_TABLE = "embedding_store";

    /** The template giving the table its tenant column and the key that includes it. */
    private static final String TENANT_TEMPLATE = "embedding_store_tenant";

    /** The placeholder of the table in the templates. */
    private static final String TABLE = "${table}";

    /** The largest dimension pgvector stores in a vector column. */
    private static final int MAX_DIMENSION = 16_000;

    /** What a table name may look like, so it is placed in a statement safely. */
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]{0,62}");

    /** What a dimension may look like, so it parses without an exception. */
    private static final Pattern DIGITS = Pattern.compile("\\d{1,5}");

    /** The placeholder of the index method in the template, whose line is dropped when there is no index. */
    private static final String METHOD = "${method}";

    /** The distance when the option names none. */
    private static final String DEFAULT_METRIC = "cosine";

    /** The index method when the option names none. */
    private static final String DEFAULT_METHOD = "hnsw";

    /** The index method of an absent index. */
    private static final String NO_INDEX = "none";

    /** The distances, by option value, with the operator class an index on them needs. */
    private static final Map<String, String> OPERATOR_CLASSES
        = Map.of(DEFAULT_METRIC, "vector_cosine_ops", "euclidean", "vector_l2_ops", "inner_product", "vector_ip_ops");

    /** The index methods. */
    private static final Set<String> METHODS = Set.of(DEFAULT_METHOD, "ivfflat", NO_INDEX);

    private PgVectorScript() {

        // Not instantiable
    }

    /**
     * Builds the script from the options.
     *
     * @param  options  the processor options.
     * @param  problems receives a diagnostic for every option that cannot be honoured.
     * @return          the script, or {@code null} when an option is invalid.
     */
    static @Nullable FrameworkScript of(final Map<String, String> options, final List<String> problems) {

        final String table = options.getOrDefault(TABLE_OPTION, DEFAULT_TABLE).strip();
        final String dimension = options.getOrDefault(DIMENSION_OPTION, "").strip();
        final String metric = options.getOrDefault(METRIC_OPTION, DEFAULT_METRIC).strip().toLowerCase(Locale.ROOT);
        final String method = options.getOrDefault(INDEX_OPTION, DEFAULT_METHOD).strip().toLowerCase(Locale.ROOT);
        final int before = problems.size();
        require(IDENTIFIER.matcher(table).matches(), TABLE_OPTION, "a plain SQL identifier", table, problems);
        require(validDimension(dimension), DIMENSION_OPTION,
            "the number of dimensions of the embedding model, 1 to " + MAX_DIMENSION, dimension, problems);
        require(OPERATOR_CLASSES.containsKey(metric), METRIC_OPTION, "cosine, euclidean or inner_product", metric,
            problems);
        require(METHODS.contains(method), INDEX_OPTION, "hnsw, ivfflat or none", method, problems);

        if (problems.size() > before) {

            return null;
        }
        return new FrameworkScript(FrameworkTables.PGVECTOR, "create_" + table,
            render(table, dimension, method, OPERATOR_CLASSES.get(metric)), Set.of(table));
    }

    private static boolean validDimension(final String dimension) {

        return DIGITS.matcher(dimension).matches()
            && Integer.parseInt(dimension) > 0
            && Integer.parseInt(dimension) <= MAX_DIMENSION;
    }

    private static void require(
        final boolean valid, final String option, final String expected, final String actual,
        final List<String> problems) {

        if (!valid) {

            problems.add("The processor option '" + option + "' must be " + expected + " but is '" + actual + "'.");
        }
    }

    private static
        String render(final String table, final String dimension, final String method, final String operatorClass) {

        final StringBuilder sql = new StringBuilder(512);

        for (final String line: FrameworkTables.read(DEFAULT_TABLE).lines().toList()) {

            if (!NO_INDEX.equals(method) || !line.contains(METHOD)) {

                sql.append(line.replace(TABLE, table)
                    .replace("${dimension}", dimension)
                    .replace(METHOD, method)
                    .replace("${operatorClass}", operatorClass)).append('\n');
            }
        }
        return sql.toString();
    }

    /**
     * The script that follows the creating script: the tenant column and the key {@code (model, tenant, id)}, added
     * after the table first shipped without them, as one guarded block that does nothing on a table that has them.
     *
     * {@snippet :
     *
     * FrameworkScript tenant = PgVectorScript.tenantColumn(created);
     * }
     *
     * @param  created the creating script.
     * @return         the follow-up script, named {@code add_}, the table and {@code _tenant}.
     */
    static FrameworkScript tenantColumn(final FrameworkScript created) {

        final String table = created.tables().iterator().next();

        return new FrameworkScript(FrameworkTables.PGVECTOR, "add_" + table + "_tenant",
            FrameworkTables.read(TENANT_TEMPLATE).replace(TABLE, table), Set.of(table), true);
    }
}
