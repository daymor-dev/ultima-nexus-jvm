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

package dev.daymor.ultimanexus.jvm.application.contract.account;

/**
 * Listens to what happens to accounts, for audit and metrics.
 *
 * <p>
 * A listener must not block and must not throw: it runs inside the flow it observes, and what it throws fails that
 * flow.
 * </p>
 *
 * {@snippet :
 *
 * AccountEvents counting = event -> meterRegistry.counter("account." + event.type()).increment();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface AccountEvents {

    /** A listener that ignores every event. */
    AccountEvents NONE = event -> {

        // Ignores every event
    };

    /**
     * Receives an event.
     *
     * @param event what happened.
     */
    void publish(AccountEvent event);
}
