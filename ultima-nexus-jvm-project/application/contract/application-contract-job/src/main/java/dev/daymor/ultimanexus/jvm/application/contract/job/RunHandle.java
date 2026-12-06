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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What a client holds to follow a run: which work it was and when it started.
 *
 * <p>
 * The handle is the run's identifier on the wire. It is derived, not stored: the run's own batches are found again in
 * the job queue from the kind and name of the work and the instant the run started, so a handle keeps working on
 * every instance of a cluster and after a restart, for as long as the queue keeps the finished jobs. It carries no
 * tenant, no identifier of a row and no secret: the tenant of a request is the tenant of the caller, never the
 * handle's, so a handle of another tenant's run reads as a run with no work. A handle is URL-safe text of at most
 * {@link #MAX_LENGTH} characters, and {@link #decode(String)} refuses everything else.
 * </p>
 *
 * {@snippet :
 *
 * RunHandle handle = new RunHandle(RunHandle.ENRICHMENT, "track-tags", Instant.now(), 3);
 *
 * Optional<RunHandle> again = RunHandle.decode(handle.encode());
 * }
 *
 * @param  kind      the kind of work: {@link #SCHEDULE}, {@link #ENRICHMENT} or {@link #EMBEDDING}.
 * @param  name      the schedule, the enrichment source or the embedding collection.
 * @param  startedAt when the run started.
 * @param  batches   how many batches the run queued, at most {@link #MAX_BATCHES}.
 * @author           Malcolm Rozé
 * @see              JobRunProgress
 * @since            0.9.0
 */
public record RunHandle(String kind, String name, Instant startedAt, int batches) {

    /** The kind of a schedule's run-now. */
    public static final String SCHEDULE = "SCHEDULE";

    /** The kind of the queued batches of an enrichment source. */
    public static final String ENRICHMENT = "ENRICHMENT";

    /** The kind of the queued batches of an embedding collection. */
    public static final String EMBEDDING = "EMBEDDING";

    /** The most batches a handle follows, which bounds every read of the queue it causes. */
    public static final int MAX_BATCHES = 1_000;

    /** The longest handle {@link #decode(String)} accepts. */
    public static final int MAX_LENGTH = 512;

    /** The group of the start in {@link #WIRE}. */
    private static final int GROUP_MILLIS = 3;

    /** The group of the batch count in {@link #WIRE}. */
    private static final int GROUP_BATCHES = 4;

    /** The accepted kinds. */
    private static final Pattern KIND = Pattern.compile("[A-Z]{1,16}");

    /** The accepted names. */
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._:-]{1,128}");

    /** The text a handle is written as, before it is encoded. */
    private static final Pattern WIRE
        = Pattern.compile("1\\|([A-Z]{1,16})\\|([A-Za-z0-9._:-]{1,128})\\|(\\d{1,15})\\|(\\d{1,4})");

    /**
     * Canonical constructor enforcing the required components and their bounds.
     *
     * @param kind      the kind of work.
     * @param name      the name of the work.
     * @param startedAt when the run started.
     * @param batches   the batches queued.
     */
    public RunHandle {

        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(startedAt, "startedAt");

        if (!KIND.matcher(kind).matches() || !NAME.matcher(name).matches()) {

            throw new IllegalArgumentException("The kind or the name of a run is outside the accepted characters.");
        }

        if (batches < 0 || batches > MAX_BATCHES) {

            throw new IllegalArgumentException("A run follows between 0 and " + MAX_BATCHES + " batches.");
        }
    }

    /**
     * Writes the handle as URL-safe text.
     *
     * {@snippet :
     *
     * String id = handle.encode();
     * }
     *
     * @return the text a client sends back.
     */
    public String encode() {

        final String wire = "1|" + kind + "|" + name + "|" + startedAt.toEpochMilli() + "|" + batches;

        return Base64.getUrlEncoder().withoutPadding().encodeToString(wire.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Reads a handle a client sent back.
     *
     * <p>
     * Anything that is not a handle written by {@link #encode()}, too long, not base 64, or outside the accepted
     * characters, is an empty result and never an exception.
     * </p>
     *
     * {@snippet :
     *
     * RunHandle handle = RunHandle.decode(id).orElseThrow();
     * }
     *
     * @param  text what the client sent.
     * @return      the handle, or empty when the text is not one.
     */
    public static Optional<RunHandle> decode(final String text) {

        Optional<RunHandle> handle = Optional.empty();

        if (!text.isEmpty() && text.length() <= MAX_LENGTH) {

            try {

                final Matcher matcher
                    = WIRE.matcher(new String(Base64.getUrlDecoder().decode(text), StandardCharsets.UTF_8));

                if (matcher.matches()) {

                    handle = Optional.of(new RunHandle(matcher.group(1), matcher.group(2),
                        Instant.ofEpochMilli(Long.parseLong(matcher.group(GROUP_MILLIS))),
                        Integer.parseInt(matcher.group(GROUP_BATCHES))));
                }
            } catch (final IllegalArgumentException | DateTimeException malformed) {

                handle = Optional.empty();
            }
        }
        return handle;
    }
}
