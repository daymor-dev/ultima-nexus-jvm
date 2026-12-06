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

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;

/**
 * The statements both stores run, and the names of their binds.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AccountSql {

    /** The columns of an account row. */
    static final String ACCOUNT_COLUMNS
        = "SELECT id, username, email, status, password_hash, email_verified_at FROM local_account ";

    /** Reads an account by identifier. */
    static final String ACCOUNT_BY_ID = ACCOUNT_COLUMNS + "WHERE id = :id";

    /** Reads an account by username, whatever the letter case. */
    static final String ACCOUNT_BY_USERNAME = ACCOUNT_COLUMNS + "WHERE lower(username) = lower(:username)";

    /** Reads an account by address, whatever the letter case. */
    static final String ACCOUNT_BY_EMAIL = ACCOUNT_COLUMNS + "WHERE lower(email) = lower(:email)";

    /** Reads an account and locks its row until the transaction ends. */
    static final String LOCK_ACCOUNT = ACCOUNT_COLUMNS + "WHERE id = :id FOR UPDATE";

    /** The advisory-lock namespace every account deletion takes, so that deletions run one after another. */
    static final int DELETION_NAMESPACE = 0x554E4A56;

    /** The advisory-lock key within the namespace. */
    static final int DELETION_KEY = 0x44454C45;

    /** Waits for the lock all deletions share, until the transaction ends. */
    static final String SERIALIZE_DELETIONS
        = "SELECT pg_advisory_xact_lock(" + DELETION_NAMESPACE + ", " + DELETION_KEY + ")";

    /** What a lock taken outside a transaction fails with: it would be released at once. */
    static final String OUTSIDE_TRANSACTION
        = "an account is locked for deletion inside a transaction, because a lock outside one is released at once";

    /** The SQLSTATE PostgreSQL reports when a lock wait exceeded {@code lock_timeout}. */
    static final String LOCK_NOT_AVAILABLE = "55P03";

    /** Reads the roles of an account. */
    static final String ROLES_OF = "SELECT role FROM local_account_role WHERE account_id = :id";

    /** Creates an account. */
    static final String INSERT_ACCOUNT = "INSERT INTO local_account "
        + "(id, username, email, status, password_hash, email_verified_at, created_at) "
        + "VALUES (:id, :username, :email, :status, :hash, :verified, :created)";

    /** Grants a role. */
    static final String INSERT_ROLE = "INSERT INTO local_account_role (account_id, role) VALUES (:id, :role)";

    /** Counts the active accounts other than one that hold a role. */
    static final String COUNT_OTHER_ACTIVE_WITH_ROLE = "SELECT count(*) FROM local_account a "
        + "JOIN local_account_role r ON r.account_id = a.id "
        + "WHERE r.role = :role AND a.status = 'ACTIVE' AND a.id <> :id";

    /** Replaces the password hash when it is still the one read. */
    static final String REPLACE_HASH = "UPDATE local_account SET password_hash = :replacement "
        + "WHERE id = :id AND password_hash IS NOT DISTINCT FROM CAST(:expected AS VARCHAR)";

    /** Counts the accounts. */
    static final String COUNT_ACCOUNTS = "SELECT count(*) FROM local_account";

    /** Reads the sign-in state of an account. */
    static final String STATE_OF
        = "SELECT failed_attempts, locked_until, token_version FROM account_sign_in_state WHERE account_id = :id";

    /** Counts one failure in one statement and answers the new count. */
    static final String INCREMENT_FAILURES
        = "INSERT INTO account_sign_in_state (account_id, failed_attempts) VALUES (:id, 1) "
            + "ON CONFLICT (account_id) DO UPDATE SET failed_attempts = account_sign_in_state.failed_attempts + 1 "
            + "RETURNING failed_attempts";

    /** Locks an account. */
    static final String LOCK = "UPDATE account_sign_in_state SET locked_until = :until WHERE account_id = :id";

    /** Clears the failure counter and the lock. */
    static final String CLEAR_FAILURES
        = "UPDATE account_sign_in_state SET failed_attempts = 0, locked_until = NULL WHERE account_id = :id";

    /** Moves the session generation in one statement and answers the new one. */
    static final String ADVANCE_VERSION
        = "INSERT INTO account_sign_in_state (account_id, token_version) VALUES (:id, 1) "
            + "ON CONFLICT (account_id) DO UPDATE SET token_version = account_sign_in_state.token_version + 1, "
            + "failed_attempts = 0, locked_until = NULL RETURNING token_version";

    /** Records a sign-in. */
    static final String INSERT_SIGN_IN
        = "INSERT INTO account_sign_in (id, account_id, authenticated_at) VALUES (:id, :account, :at)";

    /** Reads when a sign-in last authenticated. */
    static final String SIGN_IN_TIME = "SELECT authenticated_at FROM account_sign_in WHERE id = :id";

    /** Advances the time of a sign-in that belongs to the account. */
    static final String MARK_SIGN_IN
        = "UPDATE account_sign_in SET authenticated_at = :at WHERE id = :id AND account_id = :account";

    /** Stores a refresh token. */
    static final String INSERT_TOKEN = "INSERT INTO account_refresh_token "
        + "(id, account_id, family_id, token_hash, expires_at, family_expires_at, rotated_at, revoked) "
        + "VALUES (:id, :account, :family, :hash, :expires, :familyExpires, :rotated, :revoked)";

    /** Reads a refresh token by the hash of its secret. */
    static final String TOKEN_BY_HASH = "SELECT account_id, family_id, token_hash, expires_at, "
        + "family_expires_at, rotated_at, revoked FROM account_refresh_token WHERE token_hash = :hash";

    /** Spends an unspent, unrevoked token; the one conditional update that settles a race. */
    static final String CLAIM_TOKEN = "UPDATE account_refresh_token SET rotated_at = :now "
        + "WHERE token_hash = :hash AND rotated_at IS NULL AND revoked = FALSE";

    /** Revokes a family. */
    static final String REVOKE_FAMILY = "UPDATE account_refresh_token SET revoked = TRUE WHERE family_id = :family";

    /** Revokes every token of an account. */
    static final String REVOKE_ACCOUNT = "UPDATE account_refresh_token SET revoked = TRUE WHERE account_id = :account";

    /** Changes the username. */
    static final String UPDATE_USERNAME = "UPDATE local_account SET username = :username WHERE id = :id";

    /** Replaces the address and records when it was confirmed. */
    static final String UPDATE_EMAIL
        = "UPDATE local_account SET email = :email, email_verified_at = :verified WHERE id = :id";

    /** Confirms the address the code was sent to and activates an account that waited for it. */
    static final String VERIFY_EMAIL = "UPDATE local_account SET email_verified_at = :verified, "
        + "status = CASE WHEN status = '"
        + AccountStatus.PENDING.name()
        + "' THEN '"
        + AccountStatus.ACTIVE.name()
        + "' ELSE status END WHERE id = :id AND lower(email) = lower(:email)";

    /** Sets the hash whatever it was. */
    static final String OVERWRITE_HASH = "UPDATE local_account SET password_hash = :hash WHERE id = :id";

    /** Deletes the account; the roles follow by the foreign key. */
    static final String DELETE_ACCOUNT = "DELETE FROM local_account WHERE id = :id";

    /** Deletes the refresh tokens of an account. */
    static final String DELETE_TOKENS_OF = "DELETE FROM account_refresh_token WHERE account_id = :account";

    /** Deletes the sign-in records of an account. */
    static final String DELETE_SIGN_INS_OF = "DELETE FROM account_sign_in WHERE account_id = :account";

    /** Deletes the sign-in state of an account. */
    static final String DELETE_STATE_OF = "DELETE FROM account_sign_in_state WHERE account_id = :id";

    /** Stores a one-time code. */
    static final String INSERT_ONE_TIME = "INSERT INTO account_one_time_token "
        + "(id, account_id, purpose, token_hash, expires_at, consumed_at, email, created_at) "
        + "VALUES (:id, :account, :purpose, :hash, :expires, :consumed, :email, :created)";

    /** The columns of a one-time code and the table they come from. */
    static final String ONE_TIME_SELECT = "SELECT account_id, purpose, token_hash, expires_at, consumed_at, "
        + "email, created_at FROM account_one_time_token";

    /** Reads a one-time code by the hash of its secret. */
    static final String ONE_TIME_BY_HASH = ONE_TIME_SELECT + " WHERE token_hash = :hash";

    /** Reads the latest unused, unexpired code of an account for a purpose. */
    static final String OPEN_ONE_TIME = ONE_TIME_SELECT
        + " WHERE account_id = :account AND purpose = :purpose "
        + "AND consumed_at IS NULL AND expires_at > :now ORDER BY created_at DESC LIMIT 1";

    /** Redeems a one-time code in one statement: only an unused, unexpired code of the purpose is consumed. */
    static final String CLAIM_ONE_TIME
        = "UPDATE account_one_time_token SET consumed_at = :now WHERE token_hash = :hash "
            + "AND purpose = :purpose AND consumed_at IS NULL AND expires_at > :now";

    /** Consumes the unused codes of an account for a purpose. */
    static final String SUPERSEDE_ONE_TIME = "UPDATE account_one_time_token SET consumed_at = :now "
        + "WHERE account_id = :account AND purpose = :purpose AND consumed_at IS NULL";

    /** When the latest code of an account for a purpose was issued. */
    static final String LATEST_ONE_TIME
        = "SELECT max(created_at) FROM account_one_time_token WHERE account_id = :account AND purpose = :purpose";

    /** Deletes the one-time codes of an account. */
    static final String DELETE_ONE_TIME_OF = "DELETE FROM account_one_time_token WHERE account_id = :account";

    /** Finds the account a federated identity is linked to. */
    static final String LINKED_ACCOUNT = "SELECT account_id FROM account_federated_link WHERE federated_key = :key";

    /** Links an identity; a key already linked leaves the table as it was. */
    static final String INSERT_LINK = "INSERT INTO account_federated_link "
        + "(id, account_id, provider, federated_key, created_at) VALUES (:id, :account, :provider, :key, :created) "
        + "ON CONFLICT (federated_key) DO NOTHING";

    /** Lists the providers linked to an account. */
    static final String PROVIDERS_OF
        = "SELECT provider FROM account_federated_link WHERE account_id = :account ORDER BY provider";

    /** Lists the identities linked to an account, oldest first. */
    static final String PROVIDER_DETAILS_OF = "SELECT provider, federated_key, created_at AS linked_at "
        + "FROM account_federated_link WHERE account_id = :account ORDER BY created_at, federated_key";

    /**
     * Removes the links of one provider while the account keeps a password or a link to another provider. The
     * account's links are locked first and the rule is read from the rows that are still there once the lock is
     * held, so two removals racing for the last two providers cannot both pass.
     */
    static final String UNLINK = "WITH held AS (SELECT id, provider FROM account_federated_link "
        + "WHERE account_id = :account FOR UPDATE) DELETE FROM account_federated_link "
        + "WHERE id IN (SELECT id FROM held WHERE provider = :provider) "
        + "AND (EXISTS (SELECT 1 FROM held WHERE provider <> :provider) "
        + "OR EXISTS (SELECT 1 FROM local_account WHERE id = :account AND password_hash IS NOT NULL))";

    /** Deletes the links of an account. */
    static final String DELETE_LINKS_OF = "DELETE FROM account_federated_link WHERE account_id = :account";

    /** The column of the key of a link. */
    static final String FEDERATED_KEY = "federated_key";

    /** The column of the date an identity was linked. */
    static final String LINKED_AT = "linked_at";

    /** The bind name of an expiry. */
    static final String EXPIRES = "expires";

    /** The bind name of a creation time. */
    static final String CREATED = "created";

    /** The bind name of a consumption time. */
    static final String CONSUMED = "consumed";

    /** The bind name of a purpose. */
    static final String PURPOSE = "purpose";

    /** The bind name of a federated key. */
    static final String KEY = "key";

    /** The bind name of a provider. */
    static final String PROVIDER = "provider";

    /** The bind name of a confirmation time. */
    static final String VERIFIED = "verified";

    /** The column of the consumption time. */
    static final String CONSUMED_AT = "consumed_at";

    /** The column of the creation time. */
    static final String CREATED_AT = "created_at";

    /** The bind and column of an identifier. */
    static final String ID = "id";

    /** The bind and column of a username. */
    static final String USERNAME = "username";

    /** The bind and column of an address. */
    static final String EMAIL = "email";

    /** The column of a status. */
    static final String STATUS = "status";

    /** The column of a password hash. */
    static final String PASSWORD_HASH = "password_hash";

    /** The column of when an address was confirmed. */
    static final String VERIFIED_AT = "email_verified_at";

    /** The column of a role. */
    static final String ROLE = "role";

    /** The bind of an account identifier. */
    static final String ACCOUNT = "account";

    /** The bind of a family identifier. */
    static final String FAMILY = "family";

    /** The bind and column of a token hash. */
    static final String HASH = "hash";

    /** The bind of a time. */
    static final String AT = "at";

    /** The bind of a moment. */
    static final String NOW = "now";

    /** The column of the failure counter. */
    static final String FAILED_ATTEMPTS = "failed_attempts";

    /** The column of the lock. */
    static final String LOCKED_UNTIL = "locked_until";

    /** The column of the session generation. */
    static final String TOKEN_VERSION = "token_version";

    /** The column of a sign-in's time. */
    static final String AUTHENTICATED_AT = "authenticated_at";

    /** The column of a token hash. */
    static final String TOKEN_HASH = "token_hash";

    /** The column of a refresh token's account. */
    static final String ACCOUNT_ID = "account_id";

    /** The column of a refresh token's family. */
    static final String FAMILY_ID = "family_id";

    /** The column of a refresh token's end. */
    static final String EXPIRES_AT = "expires_at";

    /** The column of a family's end. */
    static final String FAMILY_EXPIRES_AT = "family_expires_at";

    /** The column of when a token was spent. */
    static final String ROTATED_AT = "rotated_at";

    /** The column of a token's revocation. */
    static final String REVOKED = "revoked";

    private AccountSql() {

        // Not instantiable
    }

    /**
     * An instant as the database column takes it.
     *
     * @param  instant the instant.
     * @return         the same instant at UTC.
     */
    static OffsetDateTime toDatabase(final Instant instant) {

        return instant.atOffset(ZoneOffset.UTC);
    }

    /**
     * The statement that bounds every lock wait of the transaction.
     *
     * @param  bound the longest a lock wait lasts, at least a millisecond.
     * @return       the statement, valid until the transaction ends.
     */
    static String boundLockWaits(final Duration bound) {

        return "SET LOCAL lock_timeout = " + Math.max(1L, bound.toMillis());
    }
}
