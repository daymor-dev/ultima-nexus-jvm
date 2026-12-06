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
 * A transport-neutral HTTP test client, so one functional test can drive a blocking or a reactive
 * application unchanged.
 *
 * <p>
 * Spring ships two test clients — {@code RestTestClient} for a servlet stack and
 * {@code WebTestClient} for a reactive one — and they share no supertype: every step of the fluent
 * chain is a distinct nested interface, so no generic signature can accept both. A functional test
 * written against either one is therefore locked to that stack.
 * </p>
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient} restates the small
 * slice of that fluent API a functional test actually uses, keeping Spring's own method names so the
 * request chains read identically, and each stack supplies an adapter. A test depends on the neutral
 * interface and runs on either stack; only the adapter it is handed changes.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.client;

import org.jspecify.annotations.NullMarked;
