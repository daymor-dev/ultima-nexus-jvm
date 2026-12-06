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
 * Relational storage for the managed-webhook registry and its deliveries.
 *
 * <p>
 * The
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.jpa.JdbcWebhookSubscriptionStore}
 * holds the endpoints consumers registered, and the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.jpa.JdbcWebhookDeliveryStore}
 * holds what is owed to them and how each attempt went. Both filter every
 * statement on the tenant column, which is what keeps one tenant's endpoints
 * and deliveries invisible to another.
 * </p>
 *
 * <p>
 * Storing deliveries rather than holding them in memory is what makes the
 * pipeline survive a restart: an attempt in flight when the process dies is
 * still owed when it comes back.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.jpa;

import org.jspecify.annotations.NullMarked;
