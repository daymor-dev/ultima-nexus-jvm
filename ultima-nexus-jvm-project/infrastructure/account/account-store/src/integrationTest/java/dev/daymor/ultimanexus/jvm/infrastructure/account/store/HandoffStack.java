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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.time.Instant;
import java.util.function.BiConsumer;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;

/**
 * One stack's hand-off store, seen through two plain operations so one test body drives the blocking and the reactive
 * store.
 *
 * @param  name  names the stack in the report.
 * @param  saver keeps a hand-off under a code hash.
 * @param  taker takes the hand-off a code hash redeems, or {@code null}.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
record HandoffStack(
    String name, BiConsumer<String, FederatedHandoff> saver, Function<String, @Nullable FederatedHandoff> taker) {

    /** The instant the stores of the tests believe it is. */
    static final Instant NOW = Instant.parse("2026-10-26T10:00:00Z");

    @Override
    public String toString() {

        return name;
    }
}
