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

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.Cors;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.InheritanceConfig;
import dev.daymor.ultimanexus.jvm.annotation.InheritanceStrategy;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Base domain record demonstrating JPA inheritance through a
 * realistic delivery-channel hierarchy.
 *
 * <p>
 * Uses {@code SINGLE_TABLE} inheritance — every subclass shares
 * one {@code notification} row, distinguished by the
 * {@code notification_type} discriminator column. The shared
 * fields ({@code subject}, {@code sentAt}) are non-nullable in
 * every channel; subclass-specific fields ({@code emailAddress},
 * {@code phoneNumber}) are nullable boxed reference types so
 * they can co-exist in the shared table without violating
 * {@code NOT NULL} constraints on rows of the other channel.
 * </p>
 *
 * <p>
 * The generated {@code NotificationEntity} receives
 * {@code @Inheritance(strategy = InheritanceType.SINGLE_TABLE)}
 * and {@code @DiscriminatorColumn(name = "notification_type")}.
 * </p>
 *
 * <p>
 * {@code @Bulk} here demonstrates the opposite end of the safety
 * spectrum from the annotation example's {@code Company} (which
 * keeps the conservative default posture): an internal admin
 * surface that exposes the full body-driven set
 * ({@code SAVE_ALL}, {@code UPDATE_ALL}, {@code PATCH_ALL},
 * {@code DELETE_ALL_BY_ID}) with {@code filterRequiredPolicy = OFF}
 * — the unfiltered-write protection is disabled because every
 * write is ID-scoped.
 * </p>
 *
 * {@snippet :
 *
 * Notification root = new Notification(null, "Account verified", Instant.now());
 * }
 *
 * @param  id      The unique identifier.
 * @param  subject The notification subject (non-nullable; shared
 *                 by every channel).
 * @param  sentAt  The send timestamp (non-nullable; shared by
 *                 every channel).
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(
    entity = @EntityConfig(
        inheritance = @InheritanceConfig(
            strategy = InheritanceStrategy.SINGLE_TABLE,
            discriminatorColumn = "notification_type")))
@Bulk(operations = {
    BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.PATCH_ALL, BulkOperation.DELETE_ALL_BY_ID
}, filterRequiredPolicy = BulkSafety.OFF)
@Secured(cors = @Cors(origins = "https://admin.example.com", methods = {
    "GET", "POST"
}))
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Notification(@Nullable UUID id, String subject, Instant sentAt) {}
