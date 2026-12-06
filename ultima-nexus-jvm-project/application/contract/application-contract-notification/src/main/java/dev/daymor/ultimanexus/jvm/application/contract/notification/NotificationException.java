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

package dev.daymor.ultimanexus.jvm.application.contract.notification;

import java.io.Serial;

/**
 * Thrown when a notification cannot be delivered.
 *
 * <p>
 * The vendor-neutral failure the active {@link NotificationPort} raises
 * for a transport error it cannot attribute to the notification itself —
 * an unreachable mail server, a refused provider credential, a
 * misconfigured channel. Callers and the generated adapter never catch a
 * mail or provider library's own exception type; the active backend
 * translates its library exception into this one.
 * </p>
 *
 * <p>
 * A refusal the backend <em>can</em> attribute, such as a rejected
 * recipient, is reported as a failed {@link NotificationResult} instead
 * of thrown, so a fan-out across several channels reports per-channel
 * outcomes rather than aborting at the first refusal.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     notificationPort.notify(notification);
 * } catch (NotificationException exception) {
 *
 *     log.error("notification delivery failed", exception);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    NotificationPort
 * @see    NotificationResult
 * @since  0.9.0
 */
public class NotificationException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception with a message.
     *
     * @param message the detail message.
     */
    public NotificationException(final String message) {

        super(message);
    }

    /**
     * Creates an exception with a message and cause.
     *
     * @param message the detail message.
     * @param cause   the underlying transport or provider failure.
     */
    public NotificationException(final String message, final Throwable cause) {

        super(message, cause);
    }
}
