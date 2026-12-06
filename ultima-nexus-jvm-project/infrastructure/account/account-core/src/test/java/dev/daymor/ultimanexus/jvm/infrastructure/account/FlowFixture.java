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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.Locale;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;

/** Every credential flow, built over in-memory stores, a fake clock and a recording mail port. */
final class FlowFixture {

    /** A password that meets the policy. */
    static final String NEW_PASSWORD = "mxkzqvbrwtjnhcdpfs";

    /** Another password that meets the policy. */
    static final String OTHER_PASSWORD = "tbwqmxnzkjrhcvdgyl";

    /** The language of every mail in the tests. */
    static final Locale LOCALE = Locale.ENGLISH;

    /** The address a person registers with. */
    static final String ADDRESS = "new.person@example.org";

    /** The username a person registers with. */
    static final String NAME = "newperson";

    /** The accounts, sessions and tokens. */
    final AccountFixture base;

    /** The one-time codes. */
    final InMemoryOneTimeTokens oneTimeTokens = new InMemoryOneTimeTokens();

    /** The federated links. */
    final InMemoryFederatedLinks links;

    /** The mails sent. */
    final RecordedMails mails = new RecordedMails();

    /** The one-time code service. */
    final OneTimeTokenService codes;

    /** Registration and address confirmation. */
    final AccountRegistration registration;

    /** Forgot and reset. */
    final PasswordRecovery recovery;

    /** The change of password. */
    final PasswordChanges passwordChanges;

    /** The first password. */
    final FirstPassword firstPassword;

    /** The change of username and address. */
    final IdentifierChanges identifierChanges;

    /** Account deletion. */
    final AccountDeletion deletion;

    /** The federated link policy. */
    final FederatedLinkPolicy linkPolicy;

    /** What the application contributes to a deletion. */
    final DeletionDoubles doubles = new DeletionDoubles();

    FlowFixture() {

        this(new AccountPolicy() {});
    }

    FlowFixture(final AccountPolicy policy) {

        this(policy, AccountSettings.defaults());
    }

    FlowFixture(final AccountPolicy policy, final AccountSettings settings) {

        base = new AccountFixture(settings);
        links = new InMemoryFederatedLinks(base.accounts, base.clock);
        codes = new OneTimeTokenService(oneTimeTokens, OneTimeSettings.defaults(), base.clock);
        final AccountMailer mailer = new AccountMailer(new EnglishAccountMailComposer(), mails);
        final FlowSupport support = new FlowSupport(codes, mailer, Publishers::await, base.clock, base.events);
        final PasswordSecurity security
            = new PasswordSecurity(PasswordPolicy.withBundledBlocklist(), AccountFixture.sharedHashing());
        final Proof proof = new Proof(base.families, base.signIn, base.stepUp);

        registration = new AccountRegistration(base.accounts, security, policy, support);
        recovery = new PasswordRecovery(base.accounts, security, base.families, support);
        passwordChanges = new PasswordChanges(base.accounts, proof, security, support);
        firstPassword = new FirstPassword(base.accounts, proof, security, support);
        identifierChanges = new IdentifierChanges(base.accounts, proof, policy, support);
        deletion = new AccountDeletion(new JournalingDirectory(base.accounts, doubles.transaction, doubles.journal),
            new AccountDeletion.Leftovers(base.tokens, base.sessions, base.states, oneTimeTokens, links), proof,
            doubles.participation(), base.check, support);
        linkPolicy = new FederatedLinkPolicy(base.accounts, links, policy, support);
    }
}
