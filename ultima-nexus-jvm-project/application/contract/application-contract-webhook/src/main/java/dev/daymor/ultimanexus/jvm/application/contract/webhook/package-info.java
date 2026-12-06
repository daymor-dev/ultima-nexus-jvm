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
 * Vendor-neutral managed-webhook contracts.
 *
 * <p>
 * A managed webhook lets an external system subscribe to this application's
 * domain events: it registers a URL once, and every matching event is then
 * delivered to it as a signed HTTP POST, retried until it is accepted or
 * abandoned. The three concerns are separated into three ports so a backend
 * can replace any one of them: {@link
 * dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscriptionPort}
 * owns the registry of endpoints, {@link
 * dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchPort}
 * performs one signed send, and {@link
 * dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryPort}
 * records what happened so an operator can inspect and replay it.
 * </p>
 *
 * <p>
 * Signing follows the Standard Webhooks specification, so a consumer can
 * verify deliveries with an off-the-shelf library in any language rather
 * than an application-specific scheme.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.webhook;

import org.jspecify.annotations.NullMarked;
