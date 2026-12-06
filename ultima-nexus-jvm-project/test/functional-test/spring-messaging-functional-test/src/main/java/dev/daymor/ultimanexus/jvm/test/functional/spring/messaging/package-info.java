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
 * Functional-test support for message-driven entities.
 *
 * <p>
 * A {@code @ExposeMessaging} entity publishes no HTTP controller, so its
 * generated functional test drives the generated Spring Cloud Stream consumers
 * through a {@code TestChannelBinder} instead of a REST client, and asserts each
 * write against the real table. {@link
 * dev.daymor.ultimanexus.jvm.test.functional.spring.messaging.MessagingTestHarness}
 * is the messaging peer of the HTTP {@code FTTestBase}; the {@code FTMessaging*}
 * suites layered on it cover the inbound write, patch and restore lifecycles.
 * </p>
 *
 * <p>
 * A store-free entity — {@code @ExposeMessaging(direction = "BOTH")} with no
 * relational store — persists nothing, so there is no table to assert against.
 * Its commands are relayed as published events instead, and the
 * {@code FTMessagingRelay*} suites on {@link
 * dev.daymor.ultimanexus.jvm.test.functional.spring.messaging.MessagingRelayHarness}
 * assert each event through the {@link
 * dev.daymor.ultimanexus.jvm.test.functional.spring.messaging.RelayedEventRecorder}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.messaging;

import org.jspecify.annotations.NullMarked;
