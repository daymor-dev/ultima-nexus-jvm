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

package dev.daymor.ultimanexus.jvm.test.functional.spring.account;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationPort;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;
import dev.daymor.ultimanexus.jvm.application.contract.notification.ReactiveNotificationPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Keeps every mail an application sends and waits a bounded time for one to arrive. It is the application's
 * {@link #blocking() blocking} or {@link #reactive() reactive} notification port, whichever its stack uses.
 *
 * <p>
 * The mail of a public flow is sent after the answer, so a test waits for it. The wait is bounded: a mail that never
 * comes fails the test with what did come.
 * </p>
 *
 * {@snippet :
 *
 * String code = mails.awaitCode("m@example.org", "Confirm your email address");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class CapturedAccountMails {

    /** The longest a test waits for a mail. */
    private static final Duration PATIENCE = Duration.ofSeconds(30);

    /** The pause between two looks. */
    private static final long POLL_MILLIS = 50;

    /** A one-time code in a body: 256 bits in hexadecimal. */
    private static final Pattern CODE = Pattern.compile("\\b[0-9a-f]{64}\\b");

    /** The mails in the order they were sent. */
    private final List<Notification> sent = new CopyOnWriteArrayList<>();

    /**
     * The mails sent to an address.
     *
     * @param  address the address.
     * @return         the mails, oldest first.
     */
    public List<Notification> to(final String address) {

        return sent.stream().filter(mail -> mail.recipients().contains(address)).toList();
    }

    /**
     * Waits for a mail with a subject to an address.
     *
     * @param  address the address.
     * @param  subject the subject, or the start of it.
     * @return         the newest such mail.
     */
    public Notification await(final String address, final String subject) {

        final long deadline = System.nanoTime() + PATIENCE.toNanos();

        while (System.nanoTime() < deadline) {

            final List<Notification> found
                = to(address).stream().filter(mail -> mail.subject().startsWith(subject)).toList();

            if (!found.isEmpty()) {

                return found.getLast();
            }

            try {

                Thread.sleep(POLL_MILLIS);
            } catch (final InterruptedException interrupted) {

                Thread.currentThread().interrupt();
                throw new AssertionError("interrupted while waiting for a mail", interrupted);
            }
        }
        throw new AssertionError("no '" + subject + "' mail to the address within " + PATIENCE + ": " + to(address));
    }

    /**
     * Waits for a mail and reads its code.
     *
     * @param  address the address.
     * @param  subject the subject, or the start of it.
     * @return         the one-time code in the body.
     */
    public String awaitCode(final String address, final String subject) {

        final Notification mail = await(address, subject);
        final Matcher found = CODE.matcher(mail.textBody());

        if (!found.find()) {

            throw new AssertionError("no code in the mail: " + mail.subject());
        }
        return found.group();
    }

    /**
     * How many mails went to an address.
     *
     * @param  address the address.
     * @return         the count.
     */
    public int count(final String address) {

        return to(address).size();
    }

    /**
     * The blocking notification port that records into this inbox.
     *
     * @return the port.
     */
    public NotificationPort blocking() {

        return notification -> {

            sent.add(notification);
            return NotificationResult.delivered(notification.channel(), "captured");
        };
    }

    /**
     * The reactive notification port that records into this inbox.
     *
     * @return the port.
     */
    public ReactiveNotificationPort reactive() {

        return notification -> ReactorFlow.toFlow(Mono.fromSupplier(() -> blocking().notify(notification)));
    }
}
