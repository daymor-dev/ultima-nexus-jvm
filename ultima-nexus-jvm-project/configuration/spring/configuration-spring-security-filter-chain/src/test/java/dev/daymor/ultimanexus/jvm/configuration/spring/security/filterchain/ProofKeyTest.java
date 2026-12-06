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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ProofKey}, pinned to the worked example RFC 7636 gives
 * in its Appendix B.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProofKeyTest {

    /** A verifier shorter than the 43 characters RFC 7636 §4.1 requires. */
    private static final String SHORT_VERIFIER = "too-short";

    @Test
    void shouldComputeRfcChallengeWhenGivenRfcVerifier() {

        assertThat(ProofKey.challengeOf(FederatedBrokerFixtures.VERIFIER)).isEqualTo(FederatedBrokerFixtures.CHALLENGE);
    }

    @Test
    void shouldAcceptVerifierThatProvesChallenge() {

        assertThat(ProofKey.verifies(FederatedBrokerFixtures.VERIFIER, FederatedBrokerFixtures.CHALLENGE)).isTrue();
    }

    @Test
    void shouldRefuseChallengeSentAsItsOwnVerifier() {

        assertThat(ProofKey.verifies(FederatedBrokerFixtures.CHALLENGE, FederatedBrokerFixtures.CHALLENGE)).isFalse();
    }

    @Test
    void shouldRefuseVerifierShorterThanRfcMinimum() {

        assertThat(ProofKey.verifies(SHORT_VERIFIER, ProofKey.challengeOf(SHORT_VERIFIER))).isFalse();
    }

    @Test
    void shouldRecognisePlainValueAsNoChallenge() {

        assertThat(ProofKey.isChallenge("plain")).isFalse();
    }

    @Test
    void shouldIssueDistinctCodes() {

        assertThat(ProofKey.newCode()).isNotEqualTo(ProofKey.newCode());
    }

    @Test
    void shouldStoreCodeUnderHashRatherThanItself() {

        final String code = ProofKey.newCode();

        assertThat(ProofKey.hashOf(code)).isNotEqualTo(code).hasSize(FederatedBrokerFixtures.CHALLENGE.length());
    }

    @Test
    void shouldRefuseStateTooShortToBeUnguessable() {

        assertThat(ProofKey.isState("abc")).isFalse();
    }
}
