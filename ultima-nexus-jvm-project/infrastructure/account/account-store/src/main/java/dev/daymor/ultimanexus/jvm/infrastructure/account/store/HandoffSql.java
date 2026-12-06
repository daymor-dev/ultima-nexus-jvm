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
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIntent;

/**
 * The SQL of the durable federated hand-off store and the way a row becomes a hand-off, shared by the JDBC and the
 * R2DBC store.
 *
 * <p>
 * A code is taken by one statement, {@code UPDATE ... RETURNING}, that stamps {@code consumed_at} on a row that is
 * unused and unexpired and hands the row back: of any number of concurrent takes exactly one sees a row, and there is
 * no read between the check and the write. The spent row stays until the retention purge removes it, so a replay is
 * refused as spent for as long as the row could have been taken.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class HandoffSql {

    /** Keeps a hand-off; the unique code hash refuses a second hand-off under one hash. */
    static final String INSERT = "INSERT INTO account_federated_code (id, code_hash, intent, client_id, provider, "
        + "subject, email, email_verified, display_name, code_challenge, redirect_uri, expires_at) "
        + "VALUES (:id, :hash, :intent, :client, :provider, :subject, :email, :verified, :name, :challenge, "
        + ":redirect, :expires)";

    /** Takes a hand-off in one statement: only an unused, unexpired code is stamped and returned. */
    static final String TAKE = "UPDATE account_federated_code SET consumed_at = :now WHERE code_hash = :hash "
        + "AND consumed_at IS NULL AND expires_at > :now "
        + "RETURNING intent, client_id, provider, subject, email, email_verified, display_name, code_challenge, "
        + "redirect_uri, expires_at";

    /** The bind of an identifier. */
    static final String ID = "id";

    /** The bind of the code hash. */
    static final String HASH = "hash";

    /** The bind and column of the intent. */
    static final String INTENT = "intent";

    /** The bind of the client. */
    static final String CLIENT = "client";

    /** The bind and column of the provider. */
    static final String PROVIDER = "provider";

    /** The bind and column of the provider's subject. */
    static final String SUBJECT = "subject";

    /** The bind and column of the address. */
    static final String EMAIL = "email";

    /** The bind of the address confirmation. */
    static final String VERIFIED = "verified";

    /** The bind of the display name. */
    static final String NAME = "name";

    /** The bind of the PKCE challenge. */
    static final String CHALLENGE = "challenge";

    /** The bind of the redirect URI. */
    static final String REDIRECT = "redirect";

    /** The bind of the expiry. */
    static final String EXPIRES = "expires";

    /** The bind of the moment of the take. */
    static final String NOW = "now";

    /** The column of the client. */
    static final String CLIENT_COLUMN = "client_id";

    /** The column of the address confirmation. */
    static final String VERIFIED_COLUMN = "email_verified";

    /** The column of the display name. */
    static final String NAME_COLUMN = "display_name";

    /** The column of the PKCE challenge. */
    static final String CHALLENGE_COLUMN = "code_challenge";

    /** The column of the redirect URI. */
    static final String REDIRECT_COLUMN = "redirect_uri";

    /** The column of the expiry. */
    static final String EXPIRES_COLUMN = "expires_at";

    /** The longest display name the table keeps. */
    static final int NAME_LENGTH = 200;

    private HandoffSql() {

        // Not instantiable
    }

    /**
     * The display name as the table keeps it: a name is cosmetic, so a longer one is cut instead of failing the
     * sign-in that carries it.
     *
     * @param  name the provider's display name.
     * @return      the name, at most {@value #NAME_LENGTH} characters, or {@code null}.
     */
    static @Nullable String storedName(final @Nullable String name) {

        if (name == null || name.length() <= NAME_LENGTH) {

            return name;
        }
        return name.substring(0, NAME_LENGTH);
    }

    /**
     * The hand-off a row holds. The provider's other claims are not kept: the table has no column for them and no
     * flow after the hand-off reads one.
     *
     * @param  identity    who the provider vouched for.
     * @param  intent      the name of the intent.
     * @param  client      the client the code was issued to.
     * @param  redirectUri the redirect URI the code was sent to.
     * @param  challenge   the client's PKCE challenge.
     * @param  expiresAt   when the code stops being accepted.
     * @return             the hand-off.
     */
    static FederatedHandoff handoff(
        final FederatedIdentity identity, final String intent, final String client, final String redirectUri,
        final String challenge, final Instant expiresAt) {

        return new FederatedHandoff(identity, FederatedIntent.valueOf(intent), client, redirectUri, challenge,
            expiresAt);
    }

    /**
     * The identity a row holds.
     *
     * @param  provider the provider.
     * @param  subject  the provider's subject.
     * @param  email    the address, when the provider gave one.
     * @param  verified whether the provider confirmed the address.
     * @param  name     the display name.
     * @return          the identity, without claims.
     */
    static FederatedIdentity identity(
        final String provider, final String subject, final @Nullable String email, final boolean verified,
        final @Nullable String name) {

        return new FederatedIdentity(provider, subject, email, verified, name, Map.of());
    }
}
