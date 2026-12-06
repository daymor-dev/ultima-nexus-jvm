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

package dev.daymor.ultimanexus.jvm.configuration.spring.account;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.test.context.assertj.AssertableReactiveWebApplicationContext;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountWebSettings;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux.ReactiveAccountAdvice;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux.ReactiveAccountController;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux.ReactiveProviderController;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux.ReactiveRegistrationController;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux.ReactiveSessionController;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux.ReactiveStepUpController;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailComposer;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.TokenClaimCheck;
import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.CsrfExemption;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountDeletionParticipation;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountTransaction;
import dev.daymor.ultimanexus.jvm.infrastructure.account.KeepOneWithRole;
import dev.daymor.ultimanexus.jvm.infrastructure.account.LinkedProviders;
import dev.daymor.ultimanexus.jvm.infrastructure.account.OneTimeSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.account.SessionGenerationCheck;
import dev.daymor.ultimanexus.jvm.infrastructure.account.store.R2dbcAccountDirectory;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests what the account module declares on a reactive application, and what an application replaces (D6 the claim
 * check is wired).
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AccountWiringTest {

    /** The requests a minute the limit test allows. */
    private static final int RATE = 5;

    /** The tables the module purges. */
    private static final int PURGES = 4;

    /** The purpose of an application of its own. */
    private static final String APP_PURPOSE = "UNSUBSCRIBE";

    /** The lifetime an application asks for. */
    private static final Duration NINETY_DAYS = Duration.ofDays(90);

    /** The runner over the module. */
    private final ReactiveWebApplicationContextRunner runner = AccountFixtures.runner();

    private void withInfrastructure(
        final String[] properties, final Consumer<AssertableReactiveWebApplicationContext> check) {

        runner.withUserConfiguration(AccountFixtures.Infrastructure.class)
            .withPropertyValues(properties)
            .run(check::accept);
    }

    @Test
    void shouldLetTheOperatorRaiseTheLifetimeOfApplicationCodesWithinTheHardCap() {

        withInfrastructure(new String[0],
            context -> assertThat(context.getBean(OneTimeSettings.class).maximumFor(APP_PURPOSE))
                .isEqualTo(OneTimeSettings.MAXIMUM));
        withInfrastructure(new String[] {
            "ultima-nexus.account.codes.application-maximum=90d"
        }, context -> {

            final OneTimeSettings settings = context.getBean(OneTimeSettings.class);

            assertThat(settings.maximumFor(APP_PURPOSE)).isEqualTo(NINETY_DAYS);
            assertThat(settings.maximumFor("PASSWORD_RESET")).as("the module's own purposes stay at a day")
                .isEqualTo(OneTimeSettings.MAXIMUM);
        });
        withInfrastructure(new String[] {
            "ultima-nexus.account.codes.application-maximum=366d"
        }, context -> assertThat(context).hasFailed()
            .getFailure()
            .hasStackTraceContaining("ultima-nexus.account.codes is not usable"));
    }

    @Test
    void shouldGateGuessabilityByDefaultAndLetTheOperatorTuneIt() {

        final String plain = "kqzvmwxjhdbpftu";

        withInfrastructure(new String[0],
            context -> assertThat(context.getBean(PasswordPolicy.class).accepts(plain, List.of())).isFalse());
        withInfrastructure(new String[] {
            "ultima-nexus.account.policy.password-min-score=0"
        }, context -> assertThat(context.getBean(PasswordPolicy.class).accepts(plain, List.of())).isTrue());
        withInfrastructure(new String[] {
            "ultima-nexus.account.policy.password-min-score=9"
        }, context -> assertThat(context).hasFailed()
            .getFailure()
            .hasStackTraceContaining("ultima-nexus.account.policy.password-min-score is not usable"));
    }

    @Test
    void shouldKeepEmaillessFederatedAccountsOffUnlessTheOperatorOptsIn() {

        withInfrastructure(new String[0],
            context -> assertThat(context.getBean(AccountPolicy.class).emaillessFederatedAllowed()).isFalse());
        withInfrastructure(new String[] {
            "ultima-nexus.account.policy.emailless-federated=true"
        }, context -> assertThat(context.getBean(AccountPolicy.class).emaillessFederatedAllowed()).isTrue());
    }

    @Test
    void shouldWireTheClaimCheckSoRevokedTokensStopWorking() {

        withInfrastructure(new String[0], context -> {

            assertThat(context).hasNotFailed();
            assertThat(context.getBeansOfType(TokenClaimCheck.class).values())
                .anyMatch(SessionGenerationCheck.class::isInstance);
        });
    }

    @Test
    void shouldMountTheRoutesBelowTheApiPrefixAndKeepTheRefreshCookieOnThem() {

        withInfrastructure(new String[] {
            "ultima-nexus.security.filter-chain.jwt.bearer-token-cookie=__Secure-access_token"
        }, context -> {

            final AccountWebSettings settings = context.getBean(AccountWebSettings.class);

            assertThat(settings.mountPath()).isEqualTo(AccountFixtures.MOUNT);
            assertThat(settings.refreshCookieName()).isEqualTo("__Secure-refresh_token");
            assertThat(settings.accessCookieName()).isEqualTo("__Secure-access_token");
            assertThat(settings.accessCookiePath()).isEqualTo("/api");
            assertThat(settings.secureCookies()).isTrue();
        });
    }

    @Test
    void shouldOpenOnlyTheRoutesThatIssueCredentialsOrCarryTheirOwnSecret() {

        withInfrastructure(new String[0], context -> {

            final PublicEndpointContribution open
                = context.getBean("ultimaNexusAccountRoutesArePublic", PublicEndpointContribution.class);

            assertThat(open.publicPaths()).contains(AccountFixtures.MOUNT + "/sign-in",
                AccountFixtures.MOUNT + "/refresh", AccountFixtures.MOUNT + "/register",
                AccountFixtures.MOUNT + "/password/reset", AccountFixtures.MOUNT + "/email/change/report");
            assertThat(open.publicPaths()).doesNotContain(AccountFixtures.MOUNT + "/account",
                AccountFixtures.MOUNT + "/sign-out-all", AccountFixtures.MOUNT + "/password/change",
                AccountFixtures.MOUNT + "/reauthenticate");
        });
    }

    @Test
    void shouldExemptTheAccountRoutesFromTheTokenOnlyBecauseTheyDefendThemselves() {

        withInfrastructure(new String[0], context -> {

            final CsrfExemption exemption
                = context.getBean("ultimaNexusAccountRoutesDefendThemselves", CsrfExemption.class);

            assertThat(exemption.pathPatterns()).containsExactly(AccountFixtures.MOUNT + "/**");
        });
    }

    @Test
    void shouldLimitTheRoutesPerAddress() {

        withInfrastructure(new String[] {
            AccountFixtures.ACCOUNT + "web.rate-limit.limit=" + RATE + "/minute"
        }, context -> {

            final RouteRateLimit limit = context.getBean(RouteRateLimit.class);

            assertThat(limit.paths()).containsExactly(AccountFixtures.MOUNT + "/**");
            assertThat(limit.policy().refillTokens()).isEqualTo(RATE);
        });
    }

    @Test
    void shouldDeclareEveryReactiveController() {

        withInfrastructure(new String[0], context -> {

            assertThat(context).hasSingleBean(ReactiveSessionController.class);
            assertThat(context).hasSingleBean(ReactiveStepUpController.class);
            assertThat(context).hasSingleBean(ReactiveRegistrationController.class);
            assertThat(context).hasSingleBean(ReactiveAccountController.class);
            assertThat(context).hasSingleBean(ReactiveProviderController.class);
            assertThat(context).hasSingleBean(LinkedProviders.class);
            assertThat(context).hasSingleBean(ReactiveAccountAdvice.class);
        });
    }

    @Test
    void shouldRegisterThePurgeOfEveryTokenTable() {

        withInfrastructure(new String[0], context -> {

            final ScheduledTaskPort port = context.getBean(ScheduledTaskPort.class);

            assertThat(context).hasSingleBean(AccountRetentionRegistered.class);
            assertThat(Mockito.mockingDetails(port).getInvocations())
                .filteredOn(invocation -> "registerReactive".equals(invocation.getMethod().getName()))
                .hasSize(PURGES);
        });
    }

    @Test
    void shouldFollowTheStackWithTheReactiveFederatedLinker() {

        withInfrastructure(new String[0],
            context -> assertThat(context).hasSingleBean(ReactiveFederatedAccountLinker.class));
    }

    @Test
    void shouldLetTheApplicationReplaceTheHooksAndAddItsBlocklistToTheBundledOne() {

        runner.withUserConfiguration(AccountFixtures.Infrastructure.class, AccountFixtures.Hooks.class).run(context -> {

            assertThat(context.getBean(AccountPolicy.class)).isSameAs(AccountFixtures.Hooks.OWN_POLICY);
            assertThat(context.getBean(AccountMailComposer.class)).isSameAs(AccountFixtures.Hooks.OWN_COMPOSER);
            assertThat(context.getBean(PasswordPolicy.class).accepts("only the application knows this one", List.of()))
                .isFalse();
            assertThat(context.getBean(PasswordPolicy.class).accepts("password1234567", List.of())).isFalse();
        });
    }

    @Test
    void shouldUseTheApplicationsDirectoryAndStillStoreTheRest() {

        runner.withUserConfiguration(AccountFixtures.Infrastructure.class, AccountFixtures.OwnDirectory.class)
            .run(context -> {

                assertThat(context).hasSingleBean(AccountDirectory.class);
                assertThat(context.getBean(AccountDirectory.class))
                    .isSameAs(AccountFixtures.OwnDirectory.OWN_DIRECTORY);
                assertThat(context).doesNotHaveBean(R2dbcAccountDirectory.class);
            });
    }

    @Test
    void shouldDeclareNothingWhenSwitchedOff() {

        withInfrastructure(new String[] {
            AccountFixtures.ACCOUNT + "enabled=false"
        }, context -> {

            assertThat(context).doesNotHaveBean(ReactiveSessionController.class);
            assertThat(context).doesNotHaveBean(AccountSettings.class);
        });
    }

    @Test
    void shouldGiveTheDeletionTheApplicationsGuardsAndRunItInTheApplicationsReactiveTransaction() {

        AccountFixtures.RecordedDeletion.EVENTS.clear();

        runner.withUserConfiguration(AccountFixtures.Infrastructure.class, AccountFixtures.RecordedDeletion.class)
            .run(context -> {

                final AccountDeletionParticipation participation = context.getBean(AccountDeletionParticipation.class);

                assertThat(participation.listeners()).containsExactly(AccountFixtures.RecordedDeletion.OWN_GUARD);

                final Flow.Publisher<Void> work = ReactorFlow.toFlow(Mono.<Void>fromRunnable(
                    () -> AccountFixtures.RecordedDeletion.EVENTS.add(AccountFixtures.RecordedDeletion.WORK)));
                ReactorFlow.toMono(context.getBean(AccountTransaction.class).required(work)).block();

                assertThat(AccountFixtures.RecordedDeletion.EVENTS).containsExactly(
                    AccountFixtures.RecordedDeletion.BEGIN, AccountFixtures.RecordedDeletion.WORK,
                    AccountFixtures.RecordedDeletion.COMMIT);
            });
    }

    @Test
    void shouldKeepOneHolderOfRoleOnlyWhenTheOperatorNamesTheRole() {

        withInfrastructure(new String[0], context -> assertThat(context).doesNotHaveBean(KeepOneWithRole.class));
        withInfrastructure(new String[] {
            "ultima-nexus.account.policy.keep-one-with-role=ADMIN"
        }, context -> assertThat(context.getBean(AccountDeletionParticipation.class).listeners())
            .hasExactlyElementsOfTypes(KeepOneWithRole.class));
    }
}
