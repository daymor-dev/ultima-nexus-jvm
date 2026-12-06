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
 * What happened, for the audit and metrics hook.
 *
 * {@snippet :
 *
 * boolean alarming = event.type() == AccountEventType.REFRESH_REUSE_DETECTED;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum AccountEventType {

    /** A password was accepted and tokens were issued. */
    SIGN_IN_SUCCEEDED,

    /** A password check failed or the sign-in was refused. */
    SIGN_IN_FAILED,

    /** Repeated failures locked the account for a while. */
    ACCOUNT_LOCKED,

    /** A password hash was replaced by a stronger one after a sign-in. */
    PASSWORD_REHASHED,

    /** A refresh token was exchanged. */
    REFRESHED,

    /** A spent refresh token was presented again, so its family was revoked. */
    REFRESH_REUSE_DETECTED,

    /** A family of refresh tokens was revoked on request. */
    FAMILY_REVOKED,

    /** Every session of an account was ended. */
    SESSIONS_ENDED,

    /** The person proved who they are again. */
    REAUTHENTICATED,

    /** The first administrator was created. */
    ADMINISTRATOR_BOOTSTRAPPED,

    /** An account was registered and waits for its address to be confirmed. */
    ACCOUNT_REGISTERED,

    /** An address was confirmed. */
    EMAIL_VERIFIED,

    /** A password reset was requested for an account. */
    PASSWORD_RESET_REQUESTED,

    /** A password was set by a reset. */
    PASSWORD_RESET,

    /** A password was changed while signed in. */
    PASSWORD_CHANGED,

    /** The first password of an account created by a federated sign-in was set. */
    PASSWORD_SET,

    /** A username was changed. */
    USERNAME_CHANGED,

    /** A change of address was requested. */
    EMAIL_CHANGE_REQUESTED,

    /** An address was changed. */
    EMAIL_CHANGED,

    /** An address change was reported as not the owner's and reverted. */
    EMAIL_CHANGE_REPORTED,

    /** An account was deleted. */
    ACCOUNT_DELETED,

    /** The application refused to delete an account, and nothing was changed. */
    ACCOUNT_DELETION_REFUSED,

    /** A federated identity was linked to an account; the event names its origin (sign-in or owner). */
    FEDERATED_LINKED,

    /** A federated provider was removed from an account; the event names its origin (always the owner). */
    FEDERATED_UNLINKED,

    /** An account was created by a federated sign-in. */
    FEDERATED_ACCOUNT_CREATED
}
