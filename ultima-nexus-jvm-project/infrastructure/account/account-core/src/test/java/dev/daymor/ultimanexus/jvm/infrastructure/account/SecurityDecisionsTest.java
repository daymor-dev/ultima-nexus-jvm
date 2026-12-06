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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fails when a security decision of the account module loses the test that fails if the decision is reversed.
 *
 * <p>
 * Each row names the decision, the test class and the test method of this module. Deleting, renaming or disabling the
 * method breaks the row.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityDecisionsTest {

    /** The decisions this module implements and the tests that guard them. */
    private static final Map<String,
        List<String>> GUARDS = Map.ofEntries(
            Map.entry("D1 password hash",
                List.of("PasswordHashingTest#newHashUsesAtLeastOwaspMinimum",
                    "SignInRehashTest#weakHashIsUpgradedOnLogin")),
            Map.entry("D2 password policy",
                List.of("PasswordPolicyTest#fifteenCharactersAreAccepted",
                    "PasswordPolicyTest#fourteenCharactersAreRejectedWithTheReason",
                    "PasswordPolicyTest#noCompositionIsDemanded",
                    "PasswordGuessabilityTest#shouldRefuseFifteenPlainLowerCaseLettersAsTooGuessable",
                    "PasswordGuessabilityTest#shouldAcceptEighteenPlainLowerCaseLetters")),
            Map.entry("D3 online guessing",
                List.of("BackoffTest#lockDoublesAndCaps", "SignInServiceTest#resetStillWorksWhenLocked")),
            Map.entry("D4 enumeration resistance",
                List.of("SignInServiceTest#identicalRefusalAcrossFiveCauses",
                    "SignInServiceTest#everyCauseOfRefusalPaysExactlyOneVerification",
                    "PasswordHashingTest#dummyHashIsGeneratedAtTheConfiguredCost",
                    "RegistrationTest#registerWithExistingAddressMailsTheOwnerAndAnswersTheSame")),
            Map.entry(
                "D5 access token",
                List.of("TokenClaimsTest#subjectIsAccountId",
                    "TokenClaimsTest#oldTokenNeverResolvesToNewHolderOfName")),
            Map.entry("D6 revocation of access tokens",
                List.of("SessionGenerationCheckTest#oldAccessTokenIs401WithinTtl")),
            Map.entry("D7 refresh token",
                List.of("RefreshFamiliesTest#reuseRevokesFamily", "RefreshFamiliesTest#concurrentRefreshOneWinner",
                    "RefreshFamiliesTest#rotationNeverExtendsPastFamilyCap")),
            Map.entry("D8 one-time tokens",
                List.of("OneTimeTokenTest#secondRedemptionFails", "OneTimeTokenTest#wrongPurposeFails",
                    "OneTimeTokenTest#expiredFails", "OneTimeTokenTest#storedValueIsHash", "ResetTest#doesNotSignIn",
                    "ApplicationCodeLifetimeTest#shouldNeverLengthenModulePurposeThroughTheApplicationApi",
                    "ApplicationCodeLifetimeTest#shouldKeepOnlyTheHashOfLongLivedCode")),
            Map.entry("D9 credential change ends sessions", List.of("CredentialChangeTest#otherSessionsEnded")),
            Map.entry("D10 step-up",
                List.of("StepUpTest#refreshDoesNotAdvanceAuthTime",
                    "StepUpTest#staleTokenGetsInsufficientUserAuthentication")),
            Map.entry("D14 federated link policy",
                List.of("LinkPolicyTest#linkedIdentityOpensOnlyItsAccountWhateverTheProviderNowSaysOfTheAddress",
                    "LinkPolicyTest#verifiedAddressLinksToTheActiveAccountThatHasConfirmedIt",
                    "LinkPolicyTest#verifiedUnknownAddressCreatesAnActiveAccountWithoutPassword",
                    "LinkPolicyTest#unverifiedAddressNeverLinksOrCreates")),
            Map.entry("D16 bootstrap administrator", List.of("AccountBootstrapTest#runsOnlyWhenEmpty")));

    private static Method find(final String guard) throws ClassNotFoundException {

        final String[] parts = guard.split("#");
        final Class<?> type = Class.forName(SecurityDecisionsTest.class.getPackageName() + "." + parts[0]);

        return Arrays.stream(type.getDeclaredMethods())
            .filter(method -> method.getName().equals(parts[1]))
            .findFirst()
            .orElseThrow(() -> new AssertionError("the guard " + guard + " no longer exists"));
    }

    @Test
    void everyDecisionKeepsItsTest() throws ClassNotFoundException {

        for (final Map.Entry<String, List<String>> decision: GUARDS.entrySet()) {

            for (final String guard: decision.getValue()) {

                assertThat(find(guard).isAnnotationPresent(Test.class))
                    .as("%s is guarded by %s, which must be an enabled test", decision.getKey(), guard)
                    .isTrue();
            }
        }
    }

    @Test
    void shouldGuardEveryDecisionOfThisModule() {

        assertThat(GUARDS.keySet()).extracting(decision -> decision.substring(0, decision.indexOf(' ')))
            .containsExactlyInAnyOrder("D1", "D2", "D3", "D4", "D5", "D6", "D7", "D8", "D9", "D10", "D14", "D16");
    }
}
