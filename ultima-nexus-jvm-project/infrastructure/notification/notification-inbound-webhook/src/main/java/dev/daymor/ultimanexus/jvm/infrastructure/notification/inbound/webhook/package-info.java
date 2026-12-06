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
 * Receives inbound webhook deliveries and hands each message to the
 * application exactly once.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.notification.inbound.webhook.InboundWebhookReceiver}
 * is the entry point: it verifies the provider's signature through
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.notification.inbound.webhook.WebhookSignatureVerifier},
 * collapses a provider's at-least-once retries to one effective handling
 * through an
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.notification.inbound.webhook.InboundMessageLedger},
 * and runs the work off the request thread so the provider is acknowledged
 * promptly.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.notification.inbound.webhook;

import org.jspecify.annotations.NullMarked;
