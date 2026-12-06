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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

/**
 * Runs the contract of an owned entity pointing at another owned entity against
 * {@link ReminderPin}, stored with JPA and pointing at a {@link Reminder}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReminderPinOwnershipFT extends AbstractReferenceScopeBodyOwnership {

    @Override
    String pins() {

        return "/api/reminder-pins";
    }

    @Override
    String targets() {

        return "/api/reminders";
    }

    @Override
    String property() {

        return "reminder";
    }

    @Override
    String replacement(final String id, final String note, final String target) {

        return pinBody(note, target);
    }
}
