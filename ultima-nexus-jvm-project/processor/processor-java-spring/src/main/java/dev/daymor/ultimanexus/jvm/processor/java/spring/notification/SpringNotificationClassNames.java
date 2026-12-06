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

package dev.daymor.ultimanexus.jvm.processor.java.spring.notification;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Centralised {@link ClassName} constants for the framework's
 * vendor-neutral notification types emitted into generated code.
 *
 * <p>
 * Mirrors the {@code SpringHttpClassNames} convention: the notification
 * output adapter generator and the store-keeping service weave reference
 * these constants rather than inlining {@code ClassName.get(package, name)}
 * string pairs.
 * </p>
 *
 * {@snippet :
 * FieldSpec.builder(SpringNotificationClassNames.NOTIFICATION_PORT, "notificationPort").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    "dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationPort"
 * @since  0.9.0
 */
@Internal
public final class SpringNotificationClassNames {

    /** {@code NotificationPort} — the outbound send seam injected into the adapter. */
    public static final ClassName NOTIFICATION_PORT = ClassName.get(Packages.CONTRACT_NOTIFICATION, "NotificationPort");

    /** {@code Notification} — the vendor-neutral outbound notification carrier. */
    public static final ClassName NOTIFICATION = ClassName.get(Packages.CONTRACT_NOTIFICATION, "Notification");

    /** {@code NotificationChannel} — the vendor-neutral channel enum. */
    public static final ClassName NOTIFICATION_CHANNEL
        = ClassName.get(Packages.CONTRACT_NOTIFICATION, "NotificationChannel");

    private SpringNotificationClassNames() {

        // Not instantiable
    }

    /**
     * Package-name constants used by the outer class fields. Nested to
     * mirror the {@code SpringHttpClassNames.Packages} convention.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** Application-layer notification contract package. */
        static final String CONTRACT_NOTIFICATION = "dev.daymor.ultimanexus.jvm.application.contract.notification";

        private Packages() {

            // Not instantiable
        }
    }
}
