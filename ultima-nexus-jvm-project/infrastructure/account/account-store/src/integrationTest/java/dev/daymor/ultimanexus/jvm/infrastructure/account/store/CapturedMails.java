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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Flow;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;
import dev.daymor.ultimanexus.jvm.application.contract.notification.ReactiveNotificationPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/** A notification port that keeps every mail, and waits a bounded time for one to arrive. */
final class CapturedMails implements ReactiveNotificationPort {

    /** The longest a test waits for a mail that is sent after the response. */
    private static final Duration PATIENCE = Duration.ofSeconds(30);

    /** The pause between two looks. */
    private static final long POLL_MILLIS = 50;

    /** A one-time code in a body: 256 bits in hexadecimal. */
    private static final Pattern CODE = Pattern.compile("\\b[0-9a-f]{64}\\b");

    /** The mails in the order they were sent. */
    private final List<Notification> sent = new CopyOnWriteArrayList<>();

    List<Notification> to(final String address) {

        return sent.stream().filter(mail -> mail.recipients().contains(address)).toList();
    }

    List<Notification> awaitMails(final String address, final int count) throws InterruptedException {

        final long deadline = System.nanoTime() + PATIENCE.toNanos();

        while (System.nanoTime() < deadline) {

            final List<Notification> found = to(address);

            if (found.size() >= count) {

                return found;
            }
            Thread.sleep(POLL_MILLIS);
        }
        throw new AssertionError("no " + count + " mail(s) to the address within " + PATIENCE + ": " + to(address));
    }

    String codeIn(final Notification mail) {

        final Matcher found = CODE.matcher(mail.textBody());

        if (!found.find()) {

            throw new AssertionError("no code in the mail: " + mail.subject());
        }
        return found.group();
    }

    @Override
    public Flow.Publisher<NotificationResult> notify(final Notification notification) {

        sent.add(notification);
        return ReactorFlow.toFlow(Mono.just(NotificationResult.delivered(notification.channel(), "captured")));
    }
}
