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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

/**
 * The words the framework's operational pages show.
 *
 * <p>
 * Separate from {@link UiText} because these are a separate concern: an application
 * that generates plain CRUD never renders a saga step or a webhook delivery, and
 * mixing both into one catalogue made a single enumeration that no reader needed
 * whole. Both share one key namespace through {@link UiWord}, so a translation file
 * does not care which catalogue a word came from.
 * </p>
 *
 * {@snippet :
 *
 * final String heading = resolver.resolve(UiOpsText.SAGA_EXECUTIONS);
 * }
 *
 * @author Malcolm Rozé
 * @see    UiWord
 * @since  0.9.0
 */
public enum UiOpsText implements UiWord {

    /** A record's change log. */
    HISTORY("History"),

    /** One entry in a change log. */
    REVISION("Revision"),

    /** When something happened. */
    WHEN("When"),

    /** Restores a record to an earlier revision. */
    RESTORE("Restore"),

    /** The values a revision changed. */
    VALUES("Values"),

    /** The field a change applies to. */
    FIELD("Field"),

    /** A subject's own data, for a privacy request. */
    SUBJECT_DATA("Subject data"),

    /** Where a subject can be reached. */
    ADDRESSES("Addresses"),

    /** The overview screen. */
    DASHBOARD("Dashboard"),

    /** A long-running transaction. */
    SAGA("Saga"),

    /** The long-running transactions in flight. */
    SAGA_EXECUTIONS("Saga executions"),

    /** The stages of a long-running transaction. */
    STEPS("Steps"),

    /** The stage that failed. */
    FAILED_STEP("Failed step"),

    /** Re-runs a failed operation. */
    REPLAY("Replay"),

    /** The registered services. */
    SERVICE_REGISTRY("Service registry"),

    /** One registered service. */
    SERVICE("Service"),

    /** A service's running copies. */
    INSTANCES("Instances"),

    /** Whether something is in use. */
    ACTIVE("Active"),

    /** Whether replicas agree. */
    CONSISTENCY("Consistency"),

    /** Who holds a lock. */
    HELD_BY("Held by"),

    /** The outbound notifications. */
    WEBHOOKS("Webhooks"),

    /** Where a notification is sent. */
    ENDPOINT("Endpoint"),

    /** The notifications sent. */
    DELIVERIES("Deliveries"),

    /** How many times something was tried. */
    ATTEMPTS("Attempts"),

    /** One thing that happened. */
    EVENT("Event"),

    /** The things that happened. */
    EVENTS("Events"),

    /** A state-machine state. */
    STATE("State"),

    /** The moves a state machine allows. */
    TRANSITIONS("Transitions"),

    /** What a revision altered. */
    CHANGE("Change"),

    /** Opens a section from the overview. */
    OPEN("Open");

    /** The word shown when nothing is translated. */
    private final String defaultText;

    UiOpsText(final String word) {

        this.defaultText = word;
    }

    @Override
    public String text() {

        return defaultText;
    }
}
