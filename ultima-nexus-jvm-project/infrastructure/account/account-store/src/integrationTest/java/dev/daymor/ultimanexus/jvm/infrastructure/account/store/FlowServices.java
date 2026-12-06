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

import java.time.Clock;
import java.util.List;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionListener;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountDeletion;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountDeletionParticipation;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountErasures;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountMailer;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountRegistration;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.BackgroundWork;
import dev.daymor.ultimanexus.jvm.infrastructure.account.EnglishAccountMailComposer;
import dev.daymor.ultimanexus.jvm.infrastructure.account.FlowSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.account.OneTimeSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.OneTimeTokenService;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordHashing;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordRecovery;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordSecurity;
import dev.daymor.ultimanexus.jvm.infrastructure.account.Proof;
import dev.daymor.ultimanexus.jvm.infrastructure.account.RefreshFamilies;
import dev.daymor.ultimanexus.jvm.infrastructure.account.SessionGenerationCheck;
import dev.daymor.ultimanexus.jvm.infrastructure.account.SignInService;
import dev.daymor.ultimanexus.jvm.infrastructure.account.StepUp;
import dev.daymor.ultimanexus.jvm.infrastructure.account.TokenIssuer;

/**
 * The credential flows wired over the real stores of one stack, with the production background runner.
 *
 * @param  registration registers and confirms.
 * @param  recovery     forgot and reset.
 * @param  signIn       signs in.
 * @param  deletion     deletes.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
record FlowServices(
    AccountRegistration registration, PasswordRecovery recovery, SignInService signIn, AccountDeletion deletion) {

    static FlowServices over(final Stores stores, final CapturedMails mails) {

        return over(stores, mails, List.of());
    }

    static FlowServices over(
        final Stores stores, final CapturedMails mails, final List<AccountDeletionListener> listeners) {

        final AccountSettings settings = AccountSettings.defaults();
        final Clock clock = Clock.systemUTC();
        final PasswordHashing hashing = PasswordHashing.withDefaults();
        final TokenIssuer issuer = new TokenIssuer(
            new NimbusJwtEncoder(new ImmutableSecret<>(StoreItSupport.signingKey())), settings, clock);
        final SessionGenerationCheck check = new SessionGenerationCheck(stores.directory(), stores.states(), settings);
        final RefreshFamilies families = new RefreshFamilies(stores.tokens(), stores.sessions(), stores.states(),
            stores.directory(), issuer, check, AccountEvents.NONE);
        final SignInService signIn = new SignInService(stores.directory(), stores.states(), hashing, families, settings,
            clock, AccountEvents.NONE);
        final StepUp stepUp
            = new StepUp(signIn, stores.sessions(), stores.states(), issuer, settings, clock, AccountEvents.NONE);
        final OneTimeTokenService codes
            = new OneTimeTokenService(stores.oneTimeTokens(), OneTimeSettings.defaults(), clock);
        final FlowSupport support = new FlowSupport(codes, new AccountMailer(new EnglishAccountMailComposer(), mails),
            BackgroundWork.detached(), clock, AccountEvents.NONE);
        final PasswordSecurity security = new PasswordSecurity(PasswordPolicy.withBundledBlocklist(), hashing);
        final AccountPolicy policy = new AccountPolicy() {};

        return new FlowServices(new AccountRegistration(stores.directory(), security, policy, support),
            new PasswordRecovery(stores.directory(), security, families, support), signIn,
            new AccountDeletion(stores.directory(),
                new AccountDeletion.Leftovers(stores.tokens(), stores.sessions(), stores.states(),
                    stores.oneTimeTokens(), stores.links()),
                new Proof(families, signIn, stepUp), new AccountDeletionParticipation(List.of(AccountErasures.none()),
                    listeners, StoreDatabase.transaction(stores)),
                check, support));
    }
}
