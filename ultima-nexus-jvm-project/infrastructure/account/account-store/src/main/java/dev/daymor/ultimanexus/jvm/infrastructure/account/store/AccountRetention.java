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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.time.Duration;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryColumn;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryTarget;

/**
 * What the account module deletes once it has expired: the same rule the {@code @Expires} annotation states on an
 * entity, declared here because the module's tables are not entities of the application.
 *
 * <p>
 * Four tables grow without bound if nothing removes their rows: refresh tokens, sign-ins, one-time codes and the
 * durable hand-off codes of the federated broker. Each purge deletes in bounded, keyed batches, oldest first, through
 * the
 * scheduling port, so one instance of a cluster runs it and the operator retunes it under
 * {@code ultima-nexus.schedule.tasks.<name>.*}. The retention is counted past the expiry, and it is what keeps a
 * <em>rotated</em> refresh token around for reuse detection: a token spent a minute before it expired must still
 * be recognised as spent when someone presents it again, and one deleted at its expiry would be refused as merely
 * unknown, without revoking its family.
 * </p>
 *
 * <p>
 * A sign-in has no expiry of its own: its refresh tokens end with the absolute lifetime of their family, and a
 * re-authentication moves its time forward but never past that lifetime. So a sign-in whose time is older than the
 * family lifetime (plus {@value #SIGN_IN_MARGIN_DAYS} days) can have no live token and authorises nothing, whether it
 * ended by sign-out, revocation or age; the purge is keyed on its time, which the schema indexes.
 * </p>
 *
 * {@snippet :
 *
 * List<AccountRetention.Purge> purges = AccountRetention.purges();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AccountRetention {

    /** The name of the refresh-token purge. */
    public static final String REFRESH_TOKENS = "account-refresh-token-expiry";

    /** The name of the sign-in purge. */
    public static final String SIGN_INS = "account-sign-in-expiry";

    /** The name of the one-time-code purge. */
    public static final String ONE_TIME_TOKENS = "account-one-time-token-expiry";

    /** The name of the federated hand-off code purge. */
    public static final String FEDERATED_CODES = "account-federated-code-expiry";

    /** The cadence of every purge: the top of every hour. */
    public static final String CRON = "0 0 * * * *";

    /** The days a sign-in is kept beyond the absolute lifetime of its refresh-token family. */
    public static final long SIGN_IN_MARGIN_DAYS = 7;

    /** How long past its expiry a refresh token is kept, in days. */
    private static final long REFRESH_DAYS = 7;

    /** The family lifetime of the module's defaults, in days. */
    private static final long DEFAULT_FAMILY_DAYS = 90;

    /** How long past its expiry a one-time code is kept, in days. */
    private static final long ONE_TIME_DAYS = 1;

    /** How long past its expiry a hand-off code is kept, in hours. */
    private static final long CODE_HOURS = 1;

    /** The most rows one delete removes. */
    private static final int BATCH_SIZE = 1_000;

    /** The most deletes one run issues. */
    private static final int MAX_BATCHES = 100;

    /** The key column of every module table. */
    private static final String ID = "id";

    /** The expiry column of every purged table. */
    private static final String EXPIRES_AT = "expires_at";

    private AccountRetention() {

        // Not instantiable
    }

    /**
     * The purges of the module, each with the policy it declares.
     *
     * {@snippet :
     *
     * for (AccountRetention.Purge purge: AccountRetention.purges()) {
     *
     *     String name = purge.target().name();
     * }
     * }
     *
     * @return the four purges, the sign-in one for the default family lifetime of 90 days.
     */
    public static List<Purge> purges() {

        return purges(Duration.ofDays(DEFAULT_FAMILY_DAYS));
    }

    /**
     * The purges of the module for a configured refresh-token family lifetime.
     *
     * {@snippet :
     *
     * List<AccountRetention.Purge> purges = AccountRetention.purges(Duration.ofDays(30));
     * }
     *
     * @param  familyLifetime the absolute lifetime of a family of refresh tokens; a sign-in is kept that long and
     *                        {@value #SIGN_IN_MARGIN_DAYS} days more, counted from its time.
     * @return                the four purges.
     */
    public static List<Purge> purges(final Duration familyLifetime) {

        return List.of(
            new Purge(new ExpiryTarget(REFRESH_TOKENS, "account_refresh_token", ID, EXPIRES_AT, ExpiryColumn.INSTANT),
                policy(Duration.ofDays(REFRESH_DAYS))),
            new Purge(new ExpiryTarget(SIGN_INS, "account_sign_in", ID, "authenticated_at", ExpiryColumn.INSTANT),
                policy(familyLifetime.plusDays(SIGN_IN_MARGIN_DAYS))),
            new Purge(new ExpiryTarget(ONE_TIME_TOKENS, "account_one_time_token", ID, EXPIRES_AT, ExpiryColumn.INSTANT),
                policy(Duration.ofDays(ONE_TIME_DAYS))),
            new Purge(new ExpiryTarget(FEDERATED_CODES, "account_federated_code", ID, EXPIRES_AT, ExpiryColumn.INSTANT),
                policy(Duration.ofHours(CODE_HOURS))));
    }

    private static ExpiryPolicy policy(final Duration retention) {

        return new ExpiryPolicy(retention, BATCH_SIZE, MAX_BATCHES);
    }

    /**
     * One purge: the table and column it works on, and the policy it declares.
     *
     * @param target the table, its key and its expiry column.
     * @param policy how long past the expiry rows are kept and how many are deleted per run.
     */
    public record Purge(ExpiryTarget target, ExpiryPolicy policy) {}
}
