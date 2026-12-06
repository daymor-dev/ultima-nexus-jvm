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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

/**
 * Reading and writing the webhook contract as the server speaks it.
 *
 * The server may add fields this runtime does not know, and omits a request's unset fields; neither may stop a client
 * from reading or writing the rest.
 */
class WebhookContractTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun shouldDecodeTheRegistrationTheServerAnswers() {
        val registration =
            json.decodeFromString<KmpWebhookRegistration>(
                """{"subscription":{"id":"s1","endpoint":"https://hooks.example.com/in","eventTypes":["Team.CREATED"],""" +
                    """"tenant":null,"active":true,"description":null,"createdAt":"2026-10-22T01:02:03Z","extra":1},""" +
                    """"secret":"shh"}"""
            )

        assertEquals("s1", registration.subscription.id)
        assertEquals(listOf("Team.CREATED"), registration.subscription.eventTypes)
        assertNull(registration.subscription.description)
        assertEquals("shh", registration.secret)
    }

    @Test
    fun shouldDecodeTheSecretARotationAnswers() {
        val rotated = json.decodeFromString<KmpWebhookSecret>("""{"secret":"whsec_new","extra":1}""")

        assertEquals("whsec_new", rotated.secret)
    }

    @Test
    fun shouldKeepTheSecretOutOfTheTextOfEveryValueThatCarriesIt() {
        val subscription =
            KmpWebhookSubscription(id = "s1", endpoint = "https://hooks.example.com/in", createdAt = "now")

        // A logged or printed value must never disclose the one-time secret.
        assertEquals("KmpWebhookSecret(secret=<redacted>)", KmpWebhookSecret("shh").toString())
        val registration = KmpWebhookRegistration(subscription, "shh").toString()
        assertFalse(registration.contains("shh"), registration)
        assertTrue(registration.contains("id=s1"), registration)
    }

    @Test
    fun shouldDecodeADeliveryWithItsEventAndAttempt() {
        val delivery =
            json.decodeFromString<KmpWebhookDelivery>(
                """{"id":"d1","subscriptionId":"s1","event":{"id":"e1","type":"Team.CREATED",""" +
                    """"entity":{"type":"Team","id":"7"},"payload":"{}","tenant":null,"occurredAt":"2026-10-22T01:02:03Z"},""" +
                    """"attempt":{"status":"FAILED","count":2,"nextAttemptAt":"2026-10-22T01:05:00Z","statusCode":503,""" +
                    """"error":"unavailable"},"updatedAt":"2026-10-22T01:03:00Z"}"""
            )

        assertEquals(KmpEntityRef("Team", "7"), delivery.event.entity)
        assertEquals("FAILED", delivery.attempt.status)
        assertEquals(503, delivery.attempt.statusCode)
    }

    @Test
    fun shouldEncodeASubscriptionRequestWithoutItsUnsetFields() {
        val body = encodedBody(KmpSubscriptionRequest(endpoint = "https://hooks.example.com/in"))

        assertEquals("""{"endpoint":"https://hooks.example.com/in"}""", body)
    }
}
