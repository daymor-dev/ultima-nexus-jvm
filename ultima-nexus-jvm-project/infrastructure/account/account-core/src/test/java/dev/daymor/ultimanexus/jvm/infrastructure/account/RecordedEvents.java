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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvent;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;

/**
 * A listener that remembers every event it is given.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RecordedEvents implements AccountEvents {

    /** The events received, in order. */
    private final List<AccountEvent> received = Collections.synchronizedList(new ArrayList<>());

    List<AccountEvent> all() {

        return List.copyOf(received);
    }

    @Override
    public void publish(final AccountEvent event) {

        received.add(event);
    }
}
