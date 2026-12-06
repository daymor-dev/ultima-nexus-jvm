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
 * The mails the account flows send, so a composer words each one.
 *
 * {@snippet :
 *
 * boolean carriesCode = AccountMailType.RESET_PASSWORD.carriesCode();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum AccountMailType {

    /** The code that confirms an address after registration. */
    VERIFY_EMAIL(true),

    /** Tells the owner of an address that someone tried to register it again. */
    ADDRESS_ALREADY_REGISTERED(false),

    /** Tells a registrant that the username is taken. */
    USERNAME_UNAVAILABLE(false),

    /** The code that sets a new password. */
    RESET_PASSWORD(true),

    /** Tells the owner that the password was changed by a reset. */
    PASSWORD_WAS_RESET(false),

    /** The code that confirms a password change. */
    CHANGE_PASSWORD(true),

    /** Tells the owner that the password was changed. */
    PASSWORD_WAS_CHANGED(false),

    /** The code that confirms a new address, sent to the new address. */
    CONFIRM_NEW_EMAIL(true),

    /** Tells the owner of the old address that it was replaced, with the code to revert it. */
    EMAIL_WAS_CHANGED(true),

    /**
     * Tells the owner of the current address that a change of the address was requested. It never names the
     * requested address and carries no code: the code goes to the requested address.
     */
    EMAIL_CHANGE_REQUESTED(false),

    /**
     * Tells the owner of an address that a sign-in provider was linked to the account that holds it, because the
     * provider vouched for the address. It does not name the provider.
     */
    PROVIDER_LINKED(false);

    /** Whether the mail carries a one-time code. */
    private final boolean code;

    AccountMailType(final boolean code) {

        this.code = code;
    }

    /**
     * Whether the mail carries a one-time code, as opposed to a notice.
     *
     * {@snippet :
     *
     * boolean carriesCode = AccountMailType.VERIFY_EMAIL.carriesCode();
     * }
     *
     * @return {@code true} when the mail carries a code.
     */
    public boolean carriesCode() {

        return code;
    }
}
