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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;
import dev.daymor.ultimanexus.jvm.annotation.InheritanceConfig;

/**
 * SMS-channel subclass of {@link Notification} demonstrating
 * {@code @DiscriminatorValue}.
 *
 * <p>
 * The generated {@code SmsNotificationEntity} receives
 * {@code @DiscriminatorValue("SMS")} and shares the parent
 * {@code NotificationEntity}'s table via single-table inheritance.
 * The subclass-specific {@code phoneNumber} field is a nullable
 * boxed reference type so it can co-exist with
 * {@link EmailNotification#emailAddress()} in the shared table.
 * </p>
 *
 * {@snippet :
 *
 * SmsNotification sms = new SmsNotification(null, "Your code: 123456", Instant.now(), "+1-555-0100");
 * }
 *
 * @param  id          The unique identifier.
 * @param  subject     The notification subject (inherited).
 * @param  sentAt      The send timestamp (inherited).
 * @param  phoneNumber The recipient phone number (nullable on the
 *                     shared table to avoid email-row conflicts).
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
@GenerateEntity(@EntityConfig(
    inheritance = @InheritanceConfig(discriminatorValue = "SMS", parent = Notification.class)))
public record SmsNotification(
    @Nullable UUID id, @Nullable String subject, @Nullable Instant sentAt, @Nullable String phoneNumber) {}
