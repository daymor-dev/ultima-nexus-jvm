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
 * Backend-agnostic managed-webhook delivery.
 *
 * <p>
 * Holds the parts of the pipeline that do not depend on where subscriptions
 * are stored: the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookEventTranslator}
 * turning a domain event into the webhook event subscribers receive, which
 * every stack's event bridge shares, the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookEventBridge}
 * offering domain events to subscribers, the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookDeliveryPipeline}
 * recording what is owed and draining it with backoff, and the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.HttpWebhookDispatcher}
 * signing and POSTing one attempt.
 * </p>
 *
 * <p>
 * Recording what is owed is separated from attempting it so that publishing
 * an event is never slowed, or failed, by a subscriber that happens to be
 * down.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook;

import org.jspecify.annotations.NullMarked;
