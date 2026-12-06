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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

/**
 * Announces how a background derivation job is going: an attempt started, an attempt failed and another will follow,
 * or the job was given up.
 *
 * <p>
 * It is the companion of {@link DerivedFilesStored}, which announces success. Together they let an application keep
 * a state of its own (converting, ready, failed) without polling the derivation status route: {@code STARTED} then
 * {@code DerivedFilesStored} for a good upload, {@code STARTED}, {@code RETRYING} per failed attempt that will be
 * retried, then {@code FAILED} for one that is not.
 * </p>
 *
 * <p>
 * <strong>When.</strong> Published after the job's state change is recorded: {@code STARTED} once the attempt holds
 * the job and found its upload still current (an attempt for a replaced upload announces nothing), {@code RETRYING}
 * and {@code FAILED} by the job queue's own retry and give-up callbacks, so {@code FAILED} is also announced for a
 * job that died at its deadline, was refused for good, or was abandoned after its worker crashed.
 * </p>
 *
 * <p>
 * <strong>Guarantees.</strong> At least once, best effort: a process lost between recording a transition and
 * announcing it never announces, a job retried after a crash announces {@code STARTED} again, and an attempt can be
 * announced twice. A consumer must be idempotent and must tolerate a missing event; the derivation status route
 * ({@code GET …/{id}/<attachment>/derivation}) stays the source of truth to correct a state from. A listener that
 * throws never fails or delays the job; the failure is logged.
 * </p>
 *
 * <p>
 * <strong>The reason</strong> is the text the status route shows as {@code lastError}: the message the derivation
 * failed with, which the framework's derivations keep free of paths, command lines and raw tool output. It is
 * bounded to {@value #MAX_REASON_LENGTH} characters and has control characters replaced, so a consumer may show or
 * forward it. A derivation of your own must keep secrets out of its exception messages.
 * </p>
 *
 * {@snippet :
 *
 * @EventListener(condition = "#event.isOf('Track', 'stream')")
 * void follow(final DerivationLifecycle event) {
 *
 *     switch (event.phase()) {
 *
 *         case STARTED -> tracks.markConverting((UUID) event.ownerId());
 *         case RETRYING -> tracks.noteRetry((UUID) event.ownerId(), event.attempt());
 *         case FAILED -> tracks.markFailed((UUID) event.ownerId(), event.reason());
 *     }
 * }
 * }
 *
 * @param  phase      what happened.
 * @param  entity     the owning entity's simple name, such as {@code Track}.
 * @param  attachment the derived attachment's path segment, such as {@code stream}.
 * @param  ownerId    the owning record's identifier.
 * @param  uploadId   the upload being derived.
 * @param  attempt    the attempt, counted from {@code 1}: the one that started, or the one that failed.
 * @param  reason     why the attempt failed or the job was given up; {@code null} for {@code STARTED}.
 * @author            Malcolm Rozé
 * @see               DerivedFilesStored
 * @since             0.9.0
 */
public record DerivationLifecycle(
    Phase phase, String entity, String attachment, Object ownerId, UUID uploadId, int attempt,
    @Nullable String reason) {

    /** The longest reason an event carries. */
    public static final int MAX_REASON_LENGTH = 2000;

    /** The reason announced when a failure left none. */
    private static final String NO_REASON = "The derivation failed without giving a reason.";

    /** The reports of failed listeners. */
    private static final System.Logger LOGGER = System.getLogger(DerivationLifecycle.class.getName());

    /**
     * Canonical constructor refusing a missing component, and bounding and cleaning the reason.
     *
     * @param phase      what happened.
     * @param entity     the owning entity.
     * @param attachment the derived attachment.
     * @param ownerId    the owning record.
     * @param uploadId   the upload being derived.
     * @param attempt    the attempt.
     * @param reason     why it failed, or {@code null} for a start.
     */
    public DerivationLifecycle {

        Objects.requireNonNull(phase, "phase");
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(attachment, "attachment");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(uploadId, "uploadId");

        if (attempt < 0) {

            throw new IllegalArgumentException("An attempt is counted from 1: " + attempt);
        }
        reason = cleaned(phase, reason);
    }

    /**
     * An attempt began.
     *
     * @param  entity     the owning entity.
     * @param  attachment the derived attachment.
     * @param  ownerId    the owning record.
     * @param  uploadId   the upload being derived.
     * @param  attempt    the attempt that began.
     * @return            the event.
     */
    public static DerivationLifecycle started(
        final String entity, final String attachment, final Object ownerId, final UUID uploadId, final int attempt) {

        return new DerivationLifecycle(Phase.STARTED, entity, attachment, ownerId, uploadId, attempt, null);
    }

    /**
     * An attempt failed and another will follow.
     *
     * @param  entity     the owning entity.
     * @param  attachment the derived attachment.
     * @param  ownerId    the owning record.
     * @param  uploadId   the upload being derived.
     * @param  attempt    the attempt that failed.
     * @param  reason     why it failed.
     * @return            the event.
     */
    public static DerivationLifecycle retrying(
        final String entity, final String attachment, final Object ownerId, final UUID uploadId, final int attempt,
        final String reason) {

        return new DerivationLifecycle(Phase.RETRYING, entity, attachment, ownerId, uploadId, attempt, reason);
    }

    /**
     * The job was given up.
     *
     * @param  entity     the owning entity.
     * @param  attachment the derived attachment.
     * @param  ownerId    the owning record.
     * @param  uploadId   the upload being derived.
     * @param  attempt    the last attempt.
     * @param  reason     why it was given up.
     * @return            the event.
     */
    public static DerivationLifecycle failed(
        final String entity, final String attachment, final Object ownerId, final UUID uploadId, final int attempt,
        final String reason) {

        return new DerivationLifecycle(Phase.FAILED, entity, attachment, ownerId, uploadId, attempt, reason);
    }

    /**
     * Whether this concerns the named derived attachment of the named entity.
     *
     * @param  entityName     the entity's simple name.
     * @param  attachmentName the derived attachment's path segment.
     * @return                {@code true} when both match.
     */
    public boolean isOf(final String entityName, final String attachmentName) {

        return entity.equals(entityName) && attachment.equals(attachmentName);
    }

    /**
     * Hands an event to a sink, logging and swallowing what the sink throws.
     *
     * <p>
     * For the generated code: a listener that fails must never fail a derivation job or stop the queue's own
     * bookkeeping.
     * </p>
     *
     * @param sink  where the event goes, such as {@code ApplicationEventPublisher::publishEvent}.
     * @param event the event.
     */
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    public static void publishQuietly(final Consumer<Object> sink, final DerivationLifecycle event) {

        try {

            sink.accept(event);
        } catch (final RuntimeException failure) {

            LOGGER.log(System.Logger.Level.WARNING,
                "A listener of the "
                    + event.phase()
                    + " announcement of "
                    + event.entity()
                    + "."
                    + event.attachment()
                    + " failed; the derivation goes on.",
                failure);
        }
    }

    private static @Nullable String cleaned(final Phase phase, final @Nullable String reason) {

        if (phase == Phase.STARTED) {

            return null;
        }
        final String flat = Objects.requireNonNullElse(reason, "").replaceAll("\\p{Cntrl}", " ").strip();

        if (flat.isEmpty()) {

            return NO_REASON;
        }

        return flat.substring(0, Math.min(flat.length(), MAX_REASON_LENGTH));
    }

    /**
     * What happened to the job.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Phase {

        /** An attempt began on a current upload. */
        STARTED,

        /** An attempt failed and another is scheduled. */
        RETRYING,

        /** The job was given up: no attempt will follow. */
        FAILED
    }
}
