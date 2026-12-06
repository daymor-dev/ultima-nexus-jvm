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

package dev.daymor.ultimanexus.jvm.example.spring.workflow.notification;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.NotificationChannel;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.SendNotification;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Account-alert entity showcasing channel notification sends in isolation.
 *
 * <p>
 * {@link SendNotification} adds a notification send to every persisted
 * write: after a create or update commits, the framework renders the
 * entity's fields into a message and delivers it over each named
 * {@link NotificationChannel} through the channel-neutral
 * {@code NotificationPort} — the same output port whichever backend
 * (mail, SMS, push, ...) an environment configures. Nothing else in the
 * app distracts from the feature.
 * </p>
 *
 * <p>
 * Because the send is a side effect that must never fire for a write that
 * rolled back, it is paired with {@link PersistJpa}: naming an output
 * adapter alone would replace the persistence default and leave the entity
 * store-free, so the persistence annotation both keeps the real store and
 * anchors the send to a committed transaction.
 * </p>
 *
 * <p>
 * The recipient here is a compile-time default; the channel's credentials
 * and per-environment recipient are supplied under
 * {@code ultima-nexus.notification.mail.*} at runtime, so the same
 * generated adapter serves every environment. With no backend configured
 * the framework logs each send and drops it, so the app still starts and
 * runs.
 * </p>
 *
 * {@snippet :
 *
 * AccountAlert alert = new AccountAlert(null, "user@example.test", "Password changed");
 * }
 *
 * @param  id        The unique identifier.
 * @param  recipient The address the alert is delivered to.
 * @param  headline  The alert headline rendered into the notification.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJpa
@SendNotification(
    channels = NotificationChannel.MAIL,
    to = "alerts@example.test",
    subject = "Account alert raised",
    body = "An account alert was created or updated.")
@Queryable(filterable = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record AccountAlert(@Nullable UUID id, String recipient, String headline) {}
