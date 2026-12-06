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
 * Vendor-neutral reading of the {@code @WebhookSubscribable} model.
 *
 * <p>
 * Turns an application's managed-webhook annotation into the shape the
 * generators emit from — a
 * {@link dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfig}
 * resolved by
 * {@link dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfigReader}
 * — so no generator has to read the annotation model itself.
 * </p>
 *
 * <p>
 * The reader also refuses an entity that offers webhooks without publishing
 * domain events. That combination compiles and starts, but every
 * subscription registered against it would stay permanently silent, so it is
 * reported at compile time rather than left to be discovered in production.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.webhook;

import org.jspecify.annotations.NullMarked;
