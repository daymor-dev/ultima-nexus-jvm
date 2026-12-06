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

/**
 * Channel-neutral contracts for sending and receiving notifications.
 *
 * <p>
 * Notifications run in two directions, each behind its own port. Sending
 * goes through {@link
 * dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationPort}
 * (or its reactive peer) carrying a neutral {@link
 * dev.daymor.ultimanexus.jvm.application.contract.notification.Notification};
 * receiving arrives through {@link
 * dev.daymor.ultimanexus.jvm.application.contract.notification.InboundNotificationPort}
 * carrying an {@link
 * dev.daymor.ultimanexus.jvm.application.contract.notification.InboundNotification}.
 * </p>
 *
 * <p>
 * One port serves every channel. The {@link
 * dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationChannel}
 * on a notification selects which backend delivers it, so a mail send
 * and an SMS send are the same call with a different channel, and a
 * single write may fan out across several channels at once. Adding a
 * channel means adding a backend behind the same port rather than a
 * second unrelated port.
 * </p>
 *
 * <p>
 * No mail, SMS, push, chat, or HTTP type appears anywhere in this
 * package — every channel library lives only in the infrastructure
 * module that implements its backend. That is what lets the generated
 * adapter stay unchanged when the backend is swapped, and what keeps
 * templates out of the core behind {@link
 * dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationTemplatePort}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.notification;

import org.jspecify.annotations.NullMarked;
