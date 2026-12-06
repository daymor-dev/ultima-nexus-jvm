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

package dev.daymor.ultimanexus.jvm.application.contract.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * A vendor-neutral RFC 9457 problem-detail carrier decoded from a failed
 * response by the active {@link ClientTransport}.
 *
 * <p>
 * Mirrors the framework's server-side error shape: the standard {@code type},
 * {@code title}, {@code status}, {@code detail}, and {@code instance} members
 * plus the application's machine-readable {@code code}, the framework's
 * {@code errors} extension — a list of per-field validation entries — and every
 * other member (for example a {@code resumeAt} timestamp) in {@link #extensions()}. A generated client surfaces this
 * through
 * {@link ClientException#problemDetail()} so a caller inspects a structured
 * error rather than parsing a response body itself. Every member is optional
 * because a downstream service may return a sparse problem document; absent
 * members are {@code null} (or an empty {@code errors} list).
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     client.save(request);
 * } catch (ClientException exception) {
 *
 *     ClientProblemDetail problem = exception.problemDetail();
 *
 *     if (problem != null) {
 *
 *         problem.errors().forEach(error -> log.warn("{}: {}", error.field(), error.message()));
 *     }
 * }
 * }
 *
 * @param  type       the RFC 9457 problem-type URI, or {@code null}.
 * @param  title      the short, human-readable summary, or {@code null}.
 * @param  status     the numeric HTTP status code, or {@code null}.
 * @param  detail     the human-readable explanation, or {@code null}.
 * @param  code       the application's machine-readable problem code (for
 *                    example {@code ai_quota_exhausted}), or {@code null}.
 * @param  errors     the per-field validation entries; never {@code null},
 *                    possibly empty, iteration-order preserved.
 * @param  extensions every member that is neither a standard one nor
 *                    {@code code} nor {@code errors}, as decoded; never
 *                    {@code null}, possibly empty, iteration-order preserved.
 * @author            Malcolm Rozé
 * @see               ClientException
 * @since             0.9.0
 */
public record ClientProblemDetail(
    @Nullable String type, @Nullable String title, @Nullable Integer status, @Nullable String detail,
    @Nullable String code, List<FieldError> errors, Map<String, Object> extensions) {

    /** The type member name. */
    private static final String TYPE = "type";

    /** The title member name. */
    private static final String TITLE = "title";

    /** The status member name. */
    private static final String STATUS = "status";

    /** The detail member name. */
    private static final String DETAIL = "detail";

    /** The instance member name. */
    private static final String INSTANCE = "instance";

    /** The code member name. */
    private static final String CODE = "code";

    /** The errors member name. */
    private static final String ERRORS = "errors";

    /** The field member name. */
    private static final String FIELD = "field";

    /** The message member name. */
    private static final String MESSAGE = "message";

    /** The members that become components rather than extensions. */
    private static final List<String> STANDARD_MEMBERS = List.of(TYPE, TITLE, STATUS, DETAIL, CODE, ERRORS);

    /**
     * Canonical constructor enforcing a non-null, defensive, order-preserving
     * copy of the field-error list.
     *
     * @param type       the problem-type URI, or {@code null}.
     * @param title      the summary, or {@code null}.
     * @param status     the status code, or {@code null}.
     * @param detail     the explanation, or {@code null}.
     * @param code       the machine-readable problem code, or {@code null}.
     * @param errors     the per-field validation entries.
     * @param extensions the remaining members.
     */
    public ClientProblemDetail {

        Objects.requireNonNull(errors, ERRORS);
        Objects.requireNonNull(extensions, "extensions");
        errors = Collections.unmodifiableList(new ArrayList<>(errors));
        extensions = Collections.unmodifiableMap(new LinkedHashMap<>(extensions));
    }

    /**
     * Reads a decoded problem document into its typed members.
     *
     * <p>
     * The standard members, {@code code} and {@code errors} become their own
     * components; every other member is kept in {@link #extensions()}. A member
     * of an unexpected JSON type is treated as absent rather than failing the
     * read, because the caller is already handling an error.
     * </p>
     *
     * {@snippet :
     *
     * ClientProblemDetail problem = ClientProblemDetail.of(Map.of("status", 503, "code", "ai_unavailable"));
     * }
     *
     * @param  members the decoded JSON object, never {@code null}.
     * @return         the problem document.
     */
    public static ClientProblemDetail of(final Map<String, ?> members) {

        final Map<String, Object> extensions = new LinkedHashMap<>(members);

        for (final String standard: STANDARD_MEMBERS) {

            extensions.remove(standard);
        }
        return new ClientProblemDetail(textOf(members.get(TYPE)), textOf(members.get(TITLE)),
            statusOf(members.get(STATUS)), textOf(members.get(DETAIL)), textOf(members.get(CODE)),
            fieldErrorsOf(members.get(ERRORS)), extensions);
    }

    /**
     * Returns the URI reference identifying this occurrence, which is kept
     * among the {@link #extensions()}.
     *
     * @return the {@code instance} member, or {@code null}.
     */
    public @Nullable String instance() {

        return textOf(extensions.get(INSTANCE));
    }

    /**
     * Decodes a failed response body as a problem document through the
     * transport's codec.
     *
     * @param  codec the codec the transport decodes bodies with.
     * @param  body  the raw response body, or {@code null}.
     * @return       the problem document, or {@code null} when the body is
     *               absent or is not a JSON object.
     */
    public static @Nullable ClientProblemDetail decode(final ClientCodec codec, final @Nullable String body) {

        if (body == null || body.isBlank()) {

            return null;
        }

        try {

            final @Nullable Map<?, ?> members = codec.decode(body, Map.class);
            return Optional.ofNullable(members).map(decoded -> of(stringKeyed(decoded))).orElse(null);
        } catch (final ClientException unreadable) {

            return null;
        }
    }

    private static Map<String, Object> stringKeyed(final Map<?, ?> members) {

        final Map<String, Object> keyed = new LinkedHashMap<>();
        members.forEach((key, value) -> keyed.put(String.valueOf(key), value));
        return keyed;
    }

    private static @Nullable Integer statusOf(final @Nullable Object value) {

        if (value instanceof final Number number) {

            return number.intValue();
        }
        return null;
    }

    private static @Nullable String textOf(final @Nullable Object value) {

        if (value instanceof final String text) {

            return text;
        }
        return null;
    }

    private static List<FieldError> fieldErrorsOf(final @Nullable Object value) {

        final List<FieldError> entries = new ArrayList<>();

        if (value instanceof final List<?> list) {

            for (final Object element: list) {

                if (element instanceof final Map<?, ?> entry) {

                    entries.add(
                        new FieldError(textOf(entry.get(FIELD)), textOf(entry.get(MESSAGE)), textOf(entry.get(CODE))));
                }
            }
        }
        return entries;
    }

    /**
     * A single per-field validation entry, matching the framework's
     * {@code errors} extension shape.
     *
     * @param  field   the offending field name, or {@code null} when the
     *                 error is not field-scoped.
     * @param  message the human-readable validation message, or {@code null}.
     * @param  code    the validation constraint code (for example
     *                 {@code NotBlank}), or {@code null}.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record FieldError(@Nullable String field, @Nullable String message, @Nullable String code) {}
}
