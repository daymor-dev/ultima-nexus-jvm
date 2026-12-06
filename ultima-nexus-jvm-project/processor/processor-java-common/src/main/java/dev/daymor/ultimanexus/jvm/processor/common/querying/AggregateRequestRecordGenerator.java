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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.Set;

/**
 * Generates a typed {@code {Entity}AggregateRequest} record from a
 * {@link QueryConfig}.
 *
 * <p>
 * The generated record carries two nullable repeatable wire
 * components:
 * </p>
 * <ul>
 * <li>{@code aggregate} — bound from
 * {@code ?aggregate=[alias:][field.]function()} (repeatable).</li>
 * <li>{@code groupBy} — bound from
 * {@code ?groupBy=field1,field2} (comma-separated or
 * repeatable).</li>
 * </ul>
 *
 * <p>
 * The record implements {@code TypedAggregateRequest} and folds the parsed components into a framework-neutral
 * {@code AggregateRequest} via {@code toAggregateRequest()}, which
 * the persistence chain consumes through
 * {@code AggregateQueryBuilder}. The set of aggregable / groupable
 * fields is emitted as private static final {@code Set<String>}
 * constants so {@code AggregateValidation} can reject any out-of-
 * allowlist request at parse time with HTTP 400.
 * </p>
 *
 * <p>
 * The record is rendered as raw source text rather than through JavaPoet,
 * because JavaPoet 1.13 has no native record support. The caller writes the
 * rendered text wherever it needs it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.ConsecutiveLiteralAppends", "PMD.ConsecutiveAppendsShouldReuse"
})
public final class AggregateRequestRecordGenerator {

    /** Filter contract package. */
    private static final String FILTER_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.filter";

    /** Trailing newline + blank fragment used between import lines. */
    private static final String SEMICOLON_BLANK = ";\n\n";

    /** Lead-in for an import statement. */
    private static final String IMPORT_LEADIN = "import ";

    /** Query configuration the record is generated from. */
    private final QueryConfig config;

    /** Canonical processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new typed aggregate-record generator.
     *
     * @param queryConfig   the query configuration; must have
     *                      {@link QueryConfig#aggregateEnabled()}
     *                      true.
     * @param processorName the canonical processor name written
     *                      to {@code @Generated}.
     */
    public AggregateRequestRecordGenerator(final QueryConfig queryConfig, final String processorName) {

        this.config = queryConfig;
        this.processorName = processorName;
    }

    /**
     * Renders the typed aggregate-request record source as a
     * string.
     *
     * @return                       the generated record source.
     * @throws IllegalStateException if {@link QueryConfig#aggregateEnabled()}
     *                               is {@code false}.
     */
    public String renderSource() {

        if (!config.aggregateEnabled()) {

            throw new IllegalStateException(
                "QueryConfig must have aggregateEnabled true to generate the typed aggregate request");
        }
        final String recordSimple = config.aggregateRequestSimpleName();
        final StringBuilder out = new StringBuilder(1_024);
        out.append("package ").append(config.packageName()).append(SEMICOLON_BLANK);
        out.append(IMPORT_LEADIN).append("java.util.List;\n");
        out.append(IMPORT_LEADIN).append("java.util.Set;\n");
        out.append(IMPORT_LEADIN).append("javax.annotation.processing.Generated;\n");
        out.append(IMPORT_LEADIN).append("org.jspecify.annotations.Nullable;\n");
        out.append(IMPORT_LEADIN).append(FILTER_PACKAGE).append(".AggregateProjection;\n");
        out.append(IMPORT_LEADIN).append(FILTER_PACKAGE).append(".AggregateRequest;\n");
        out.append(IMPORT_LEADIN).append(FILTER_PACKAGE).append(".AggregateValidation;\n");
        out.append(IMPORT_LEADIN).append(FILTER_PACKAGE).append(".TypedAggregateRequest;\n\n");

        out.append("@Generated(\"").append(processorName).append("\")\n");
        out.append("public record ").append(recordSimple).append('(');
        out.append("\n        @Nullable List<String> aggregate,\n");
        out.append("        @Nullable List<String> groupBy");
        out.append("\n    ) implements TypedAggregateRequest {\n\n");
        renderAllowlistConstants(out);
        renderToAggregateRequest(out);
        out.append("}\n");
        return out.toString();
    }

    private void renderAllowlistConstants(final StringBuilder out) {

        out.append("    private static final Set<String> AGGREGATABLE_FIELDS = ");
        appendStringSetLiteral(out, config.aggregable());
        out.append(SEMICOLON_BLANK);
        out.append("    private static final Set<String> GROUPABLE_FIELDS = ");
        appendStringSetLiteral(out, config.groupable());
        out.append(SEMICOLON_BLANK);
    }

    private static void appendStringSetLiteral(final StringBuilder out, final Set<String> values) {

        if (values.isEmpty()) {

            out.append("Set.of()");
            return;
        }
        out.append("Set.of(");
        boolean first = true;

        for (final String value: values.stream().sorted().toList()) {

            if (!first) {

                out.append(", ");
            }
            out.append('"').append(value).append('"');
            first = false;
        }
        out.append(')');
    }

    private static void renderToAggregateRequest(final StringBuilder out) {

        out.append("    @Override\n    public AggregateRequest toAggregateRequest() {\n\n");
        out.append("        final List<AggregateProjection> projections"
            + " = AggregateValidation.validate(aggregate, AGGREGATABLE_FIELDS);\n");
        out.append("        final List<String> groupByPaths"
            + " = AggregateValidation.validateGroupBy(groupBy, GROUPABLE_FIELDS);\n");
        out.append("        return AggregateValidation.toAggregateRequest(projections, groupByPaths);\n");
        out.append("    }\n");
    }
}
