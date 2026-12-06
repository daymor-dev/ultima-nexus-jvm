/*
 * Copyright (C) 2026 daymor.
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
 * What a one-time code may be used for: a code issued for one purpose is refused for every other.
 *
 * {@snippet :
 *
 * String stored = OneTimePurpose.PASSWORD_RESET.name();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum OneTimePurpose {

    /** Confirms that the owner of an address received mail there. */
    EMAIL_VERIFICATION,

    /** Sets a new password for an account whose owner forgot it. */
    PASSWORD_RESET,

    /** Confirms a password change made while signed in. */
    PASSWORD_CHANGE,

    /** Confirms a new address, sent to that address. */
    EMAIL_CHANGE,

    /** Lets the owner revert an address change, sent to the old address. */
    EMAIL_CHANGE_REPORT
}
