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

package dev.daymor.ultimanexus.kmp.client

import kotlinx.serialization.Serializable

/**
 * The webhook contract a client reads and writes — the multiplatform mirrors of the server's `SubscriptionRequest`,
 * `WebhookSubscription`, `WebhookRegistration`, `WebhookSecret`, `WebhookDelivery`, `WebhookEvent`, `WebhookAttempt`
 * and `EntityRef`.
 *
 * Used by the webhook methods a generated client offers for an entity that can be subscribed to. Written by hand rather
 * than generated for the same reason [KmpStoredFile] is: they are the same shape for every entity. Instants and
 * statuses stay text so a client built against this runtime still decodes a value a newer server adds.
 *
 * ```kotlin
 * val registration = client.registerWebhookSubscription(
 *     KmpSubscriptionRequest(endpoint = "https://hooks.example.com/in", eventTypes = listOf("track.created")),
 * )
 * val secret = registration?.secret
 * val rotated = registration?.let { client.rotateWebhookSecret(it.subscription.id) }?.secret
 * ```
 */

/**
 * What a caller asks for when it subscribes an endpoint.
 *
 * @property endpoint where deliveries are posted.
 * @property eventTypes the event types wanted, or `null` for every type.
 * @property description a note for whoever reads the subscription later.
 */
@Serializable
public data class KmpSubscriptionRequest(
    public val endpoint: String? = null,
    public val eventTypes: List<String>? = null,
    public val description: String? = null,
)

/**
 * A registered subscription as the server reports it.
 *
 * @property id the subscription's identifier.
 * @property endpoint where deliveries are posted.
 * @property eventTypes the event types it receives.
 * @property tenant the tenant it belongs to, or `null`.
 * @property active whether deliveries are still being made.
 * @property description the note given at registration, or `null`.
 * @property createdAt when it was registered, as an ISO-8601 instant.
 */
@Serializable
public data class KmpWebhookSubscription(
    public val id: String,
    public val endpoint: String,
    public val eventTypes: List<String> = emptyList(),
    public val tenant: String? = null,
    public val active: Boolean = true,
    public val description: String? = null,
    public val createdAt: String,
)

/**
 * The answer to a registration: the subscription and the secret that signs its deliveries, shown once. The text form
 * leaves the secret out, so the value can be logged without leaking the credential.
 *
 * @property subscription the registered subscription.
 * @property secret the signing secret.
 */
@Serializable
public data class KmpWebhookRegistration(public val subscription: KmpWebhookSubscription, public val secret: String) {
    override fun toString(): String = "KmpWebhookRegistration(subscription=$subscription, secret=<redacted>)"
}

/**
 * The answer to a rotation: the fresh secret that signs the subscription's deliveries from now on, shown once. The text
 * form leaves the secret out, so the value can be logged without leaking the credential.
 *
 * @property secret the new signing secret.
 */
@Serializable
public data class KmpWebhookSecret(public val secret: String) {
    override fun toString(): String = "KmpWebhookSecret(secret=<redacted>)"
}

/**
 * The record an event refers to.
 *
 * @property type the entity's type name.
 * @property id the entity's identifier as text.
 */
@Serializable public data class KmpEntityRef(public val type: String, public val id: String)

/**
 * An event a subscription is told about.
 *
 * @property id the event's identifier.
 * @property type the event type.
 * @property entity the record it is about.
 * @property payload the event body as the JSON text the server sent.
 * @property tenant the tenant it happened in, or `null`.
 * @property occurredAt when it happened, as an ISO-8601 instant.
 */
@Serializable
public data class KmpWebhookEvent(
    public val id: String,
    public val type: String,
    public val entity: KmpEntityRef,
    public val payload: String,
    public val tenant: String? = null,
    public val occurredAt: String,
)

/**
 * How delivering one event went.
 *
 * @property status `PENDING`, `DELIVERED`, `FAILED` or `DEAD_LETTERED`.
 * @property count how many attempts have been made.
 * @property nextAttemptAt when the next attempt is due, as an ISO-8601 instant, or `null` when none is.
 * @property statusCode the receiver's last HTTP status, or `null`.
 * @property error why the last attempt failed, or `null`.
 */
@Serializable
public data class KmpWebhookAttempt(
    public val status: String,
    public val count: Int,
    public val nextAttemptAt: String? = null,
    public val statusCode: Int? = null,
    public val error: String? = null,
)

/**
 * One event's delivery to one subscription.
 *
 * @property id the delivery's identifier, as given to a replay.
 * @property subscriptionId the subscription it was made for.
 * @property event the event delivered.
 * @property attempt how delivering it has gone.
 * @property updatedAt when the delivery last changed, as an ISO-8601 instant.
 */
@Serializable
public data class KmpWebhookDelivery(
    public val id: String,
    public val subscriptionId: String,
    public val event: KmpWebhookEvent,
    public val attempt: KmpWebhookAttempt,
    public val updatedAt: String,
)
