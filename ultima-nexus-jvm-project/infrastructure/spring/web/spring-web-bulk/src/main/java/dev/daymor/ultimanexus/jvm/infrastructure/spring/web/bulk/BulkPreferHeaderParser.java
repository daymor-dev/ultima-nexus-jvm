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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkReturnRepresentation;
import dev.daymor.ultimanexus.jvm.application.exception.BulkUpsertNotSupportedException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Parses the per-request {@code Prefer:} header directives
 * (<a href="https://www.rfc-editor.org/rfc/rfc7240">RFC 7240</a>)
 * and the bulk query parameters ({@code ?dryRun}, {@code ?limit},
 * {@code ?order}, {@code ?confirmEmpty}) into a single
 * {@link BulkPreferences}.
 *
 * <p>
 * Recognised {@code Prefer:} directives (case-insensitive token
 * names; comma-separated within a header and across repeated
 * headers):
 * </p>
 * <ul>
 * <li>{@code tx=rollback} — dry-run (execute, report, roll back);
 * {@code tx=commit} — explicit no-op; {@code tx=all-or-nothing},
 * {@code tx=partial}, {@code tx=best-effort} — transaction-strategy
 * override.</li>
 * <li>{@code return=representation} / {@code return=full} — the
 * default; {@code return=minimal} — omit {@code outcomes[].item};
 * {@code return=headers-only} — empty body, summary on
 * headers.</li>
 * <li>{@code max-affected=N} — downward-only per-request cap on the
 * affected-row count (clamped to the configured cap by the safety
 * validator).</li>
 * <li>{@code handling=strict} — reject the whole request when any
 * item is malformed; {@code handling=lenient} — skip malformed
 * items.</li>
 * <li>{@code missing=default} — on a filtered {@code PUT}, columns
 * absent from the replacement template keep the target row's
 * current value rather than being overwritten with {@code NULL}.</li>
 * <li>{@code count=exact} — request an exact affected-row count;
 * this is already the framework's behaviour for filtered writes,
 * so it is accepted as a no-op (other {@code count} values such as
 * {@code planned} / {@code estimated} are rejected).</li>
 * <li>{@code resolution=merge-duplicates} /
 * {@code resolution=ignore-duplicates} — on {@code SAVE_ALL}, an
 * upsert request; recognised but not yet supported, so it raises
 * {@link BulkUpsertNotSupportedException} (HTTP 422).</li>
 * </ul>
 *
 * <p>
 * The {@code tx} directive is the single source of two outputs:
 * {@code tx=rollback} sets {@link BulkPreferences#dryRun()},
 * everything else maps to {@link BulkPreferences#strategyOverride()}.
 * A malformed directive value (e.g. {@code tx=maybe},
 * {@code max-affected=abc}) raises {@link InvalidInputException},
 * which the framework's exception handler renders as HTTP 400
 * {@code application/problem+json}. Unknown directive tokens are
 * ignored for forward compatibility, matching RFC 7240's
 * "preference may be ignored" model.
 * </p>
 *
 * {@snippet :
 *
 * BulkPreferHeaderParser parser = new BulkPreferHeaderParser();
 *
 * BulkPreferences prefs
 *     = parser.parse(List.of("tx=rollback, handling=strict, return=minimal"), BulkQueryParams.none());
 * // prefs.dryRun() == true, prefs.strictHandling() == Boolean.TRUE,
 * // prefs.returnRepresentation() == BulkReturnRepresentation.MINIMAL
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkPreferences
 * @since  0.9.0
 */
public final class BulkPreferHeaderParser {

    /** HTTP request header carrying the RFC 7240 preferences. */
    public static final String PREFER_HEADER = "Prefer";

    /** Query-parameter / directive value treated as boolean {@code true}. */
    private static final String TRUE_TOKEN = "true";

    /** RFC 7240 {@code tx} preference name. */
    private static final String TX = "tx";

    /** RFC 7240 {@code return} preference name. */
    private static final String RETURN = "return";

    /** {@code max-affected} preference name. */
    private static final String MAX_AFFECTED = "max-affected";

    /** {@code handling} preference name. */
    private static final String HANDLING = "handling";

    /** {@code missing} preference name. */
    private static final String MISSING = "missing";

    /** {@code count} preference name. */
    private static final String COUNT = "count";

    /** {@code resolution} preference name. */
    private static final String RESOLUTION = "resolution";

    /**
     * Parses the {@code Prefer:} header values and the bulk query
     * parameters into a {@link BulkPreferences}.
     *
     * @param  preferHeaders         the raw {@code Prefer:} header
     *                               values (one entry per header
     *                               occurrence; each may itself be
     *                               comma-separated), or
     *                               {@code null} / empty when the
     *                               request carried none.
     * @param  queryParams           the raw bulk query-parameter
     *                               values; never {@code null} (use
     *                               {@link BulkQueryParams#none()}
     *                               when none were present).
     * @return                       the resolved preferences.
     * @throws InvalidInputException when a recognised directive
     *                               carries a malformed value, or
     *                               {@code ?limit} is non-numeric /
     *                               not positive.
     */
    public BulkPreferences parse(@Nullable final List<String> preferHeaders, final BulkQueryParams queryParams) {

        final BulkPreferences.Builder builder = BulkPreferences.builder();
        applyPreferHeaders(preferHeaders, builder);

        if (isTrueToken(queryParams.dryRun())) {

            builder.dryRun(true);
        }
        builder.limit(parsePositiveInt(queryParams.limit(), "?limit"));
        builder.order(blankToNull(queryParams.order()));
        builder.confirmEmpty(isTrueToken(queryParams.confirmEmpty()));
        return builder.build();
    }

    private static
        void applyPreferHeaders(@Nullable final List<String> preferHeaders, final BulkPreferences.Builder builder) {

        if (preferHeaders == null) {

            return;
        }

        for (final String header: preferHeaders) {

            if (header == null) {

                continue;
            }

            for (final String token: header.split(",")) {

                applyDirective(token.trim(), builder);
            }
        }
    }

    private static void applyDirective(final String token, final BulkPreferences.Builder builder) {

        if (token.isEmpty()) {

            return;
        }
        final String name = directiveName(token);
        final String value = unquote(directiveValue(token));

        switch (name) {

            case TX -> applyTx(value, builder);
            case RETURN -> builder.returnRepresentation(parseReturn(value));
            case MAX_AFFECTED -> builder.maxAffectedOverride(parsePositiveInt(value, "Prefer max-affected"));
            case HANDLING -> builder.strictHandling(parseHandling(value));
            case MISSING -> builder.missingAsDefault("default".equalsIgnoreCase(value));
            case COUNT -> requireSupportedCount(value);
            case RESOLUTION -> rejectUpsert(value);
            default -> {

                // Unknown directives are ignored for forward compatibility (RFC 7240)
            }
        }
    }

    private static String directiveName(final String token) {

        final int eq = token.indexOf('=');

        if (eq < 0) {

            return token.trim().toLowerCase(Locale.ROOT);
        }
        return token.substring(0, eq).trim().toLowerCase(Locale.ROOT);
    }

    private static String directiveValue(final String token) {

        final int eq = token.indexOf('=');

        if (eq < 0) {

            return "";
        }
        return token.substring(eq + 1).trim();
    }

    private static void applyTx(final String value, final BulkPreferences.Builder builder) {

        switch (value.toLowerCase(Locale.ROOT)) {

            case "rollback" -> builder.dryRun(true);
            case "commit" -> builder.dryRun(false);
            case "all-or-nothing", "all_or_nothing" -> builder.strategyOverride(BulkStrategy.ALL_OR_NOTHING);
            case "partial" -> builder.strategyOverride(BulkStrategy.PARTIAL);
            case "best-effort", "best_effort" -> builder.strategyOverride(BulkStrategy.BEST_EFFORT);
            default -> throw new InvalidInputException("Unsupported Prefer tx directive: '"
                + value
                + "' (expected rollback, commit, all-or-nothing, partial, or best-effort)");
        }
    }

    private static BulkReturnRepresentation parseReturn(final String value) {

        return switch (value.toLowerCase(Locale.ROOT)) {

            case "representation", "full", "" -> BulkReturnRepresentation.FULL;
            case "minimal" -> BulkReturnRepresentation.MINIMAL;
            case "headers-only", "headers_only" -> BulkReturnRepresentation.HEADERS_ONLY;
            default -> throw new InvalidInputException("Unsupported Prefer return directive: '"
                + value
                + "' (expected representation, minimal, or headers-only)");
        };
    }

    @Nullable
    private static Boolean parseHandling(final String value) {

        return switch (value.toLowerCase(Locale.ROOT)) {

            case "strict" -> Boolean.TRUE;
            case "lenient" -> Boolean.FALSE;
            default -> throw new InvalidInputException(
                "Unsupported Prefer handling directive: '" + value + "' (expected strict or lenient)");
        };
    }

    private static void requireSupportedCount(final String value) {

        switch (value.toLowerCase(Locale.ROOT)) {

            case "exact", "" -> {

                // Exact counting is already the framework's behaviour for filtered writes — accepted as a no-op
            }
            default -> throw new InvalidInputException(
                "Unsupported Prefer count directive: '" + value + "' (only 'exact' is supported)");
        }
    }

    private static void rejectUpsert(final String value) {

        switch (value.toLowerCase(Locale.ROOT)) {

            case "merge-duplicates", "merge_duplicates", "ignore-duplicates",
                "ignore_duplicates" -> throw new BulkUpsertNotSupportedException("Prefer: resolution="
                    + value
                    + " requires a business key on the entity; bulk upsert is not yet supported — omit the directive"
                    + " to create the items unconditionally");
            default -> throw new InvalidInputException("Unsupported Prefer resolution directive: '"
                + value
                + "' (expected merge-duplicates or ignore-duplicates)");
        }
    }

    @Nullable
    private static Integer parsePositiveInt(@Nullable final String raw, final String what) {

        final String trimmed = blankToNull(raw);

        if (trimmed == null) {

            return null;
        }
        final int parsed;

        try {

            parsed = Integer.parseInt(trimmed);
        } catch (final NumberFormatException cause) {

            throw new InvalidInputException(what + " must be an integer, but was '" + trimmed + "'", cause);
        }

        if (parsed <= 0) {

            throw new InvalidInputException(what + " must be positive, but was " + parsed);
        }
        return parsed;
    }

    private static boolean isTrueToken(@Nullable final String value) {

        return value != null && TRUE_TOKEN.equalsIgnoreCase(value.trim());
    }

    private static String unquote(final String value) {

        if (value.length() >= 2 && value.charAt(0) == '"' && value.charAt(value.length() - 1) == '"') {

            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    @Nullable
    private static String blankToNull(@Nullable final String value) {

        if (value == null) {

            return null;
        }
        final String trimmed = value.trim();

        if (trimmed.isEmpty()) {

            return null;
        }
        return trimmed;
    }
}
