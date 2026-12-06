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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;
import dev.daymor.ultimanexus.jvm.application.contract.notification.ReactiveNotificationPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/** A notification port that keeps every mail it was given, so a test can read the code a person would read. */
final class RecordedMails implements ReactiveNotificationPort {

    /** A one-time code in a body: 256 bits in hexadecimal. */
    private static final Pattern CODE = Pattern.compile("\\b[0-9a-f]{64}\\b");

    /** Whether the port reports a mail as not delivered. */
    private final AtomicBoolean failing = new AtomicBoolean();

    /** The mails in the order they were sent. */
    private final List<Notification> sent = Collections.synchronizedList(new ArrayList<>());

    List<Notification> all() {

        return List.copyOf(sent);
    }

    List<Notification> to(final String address) {

        return all().stream().filter(mail -> mail.recipients().contains(address)).toList();
    }

    void clear() {

        sent.clear();
    }

    /** Makes the port report every later mail as not delivered. */
    void failDelivery() {

        failing.set(true);
    }

    boolean codeIsIn(final Notification mail) {

        return CODE.matcher(mail.textBody()).find();
    }

    Notification last(final String address) {

        final List<Notification> mails = to(address);

        return mails.get(mails.size() - 1);
    }

    String codeIn(final Notification mail) {

        final Matcher found = CODE.matcher(mail.textBody());

        if (!found.find()) {

            throw new AssertionError("no code in the mail: " + mail.subject());
        }
        return found.group();
    }

    String lastCodeTo(final String address) {

        return codeIn(last(address));
    }

    @Override
    public Flow.Publisher<NotificationResult> notify(final Notification notification) {

        sent.add(notification);

        if (failing.get()) {

            return ReactorFlow.toFlow(Mono.just(NotificationResult.failed(notification.channel(), "refused")));
        }
        return ReactorFlow
            .toFlow(Mono.just(NotificationResult.delivered(notification.channel(), "message-" + sent.size())));
    }
}
