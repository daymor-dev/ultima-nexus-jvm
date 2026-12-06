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
 * Notification codegen support for the Spring emission tier.
 *
 * <p>
 * Holds
 * {@link dev.daymor.ultimanexus.jvm.processor.java.spring.notification.SpringNotificationClassNames},
 * the centralised {@link com.squareup.javapoet.ClassName} constants for the
 * vendor-neutral notification contract types generated code references. The
 * notification output adapter generator lives in the stack (Tier-2) module
 * and uses these constants so it never inlines the application-layer
 * notification package + simple-name pairs.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.spring.notification;

import org.jspecify.annotations.NullMarked;
