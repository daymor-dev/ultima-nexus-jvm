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

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FederatedIdentityFactory}, covering the claim shapes
 * real providers differ on: a missing subject, a blank one, an unverified
 * address, and an address the provider omitted entirely.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedIdentityFactoryTest {

    /** The registration the tests read claims for. */
    private static final String PROVIDER = "google";

    /** The claim the tests carry the subject in. */
    private static final String SUBJECT_CLAIM = "sub";

    /** The subject value the tests assert on. */
    private static final String SUBJECT = "104397823409128374";

    /** The claim carrying the address. */
    private static final String EMAIL_CLAIM = "email";

    /** The address the tests assert on. */
    private static final String EMAIL = "alice@example.com";

    /** A provider-specific claim, Google's hosted domain. */
    private static final String HOSTED_DOMAIN_CLAIM = "hd";

    /** The domain the tests assert a provider-specific claim with. */
    private static final String DOMAIN = "example.com";

    /** The subject a non-OIDC provider identifies the person by. */
    private static final String NUMERIC_ID = "12345";

    /** Separates the provider from the subject in an identity's key. */
    private static final String KEY_SEPARATOR = ":";

    /** A provider identifying people by a JSON number. */
    private static final String GITHUB = "github";

    /** The claim GitHub carries its numeric identifier in. */
    private static final String GITHUB_SUBJECT_CLAIM = "id";

    /** A numeric identifier as a JSON parser reads it. */
    private static final int GITHUB_ID = 583_231;

    /** A numeric identifier past the range of an int. */
    private static final long LARGE_ID = 9_007_199_254_740_993L;

    /** Tests over the subject, which is the only mandatory claim. */
    @Nested
    class Subject {

        /** A present subject is read through to the identity. */
        @Test
        void shouldReadSubjectWhenProviderReturnsIt() {

            final Map<String, Object> claims = Map.of(SUBJECT_CLAIM, SUBJECT);

            final FederatedIdentity identity = FederatedIdentityFactory.from(PROVIDER, SUBJECT_CLAIM, claims);

            assertThat(identity.key()).isEqualTo(PROVIDER + KEY_SEPARATOR + SUBJECT);
        }

        /**
         * A missing subject fails loudly. Continuing would link the sign-in to
         * whatever attribute happened to be present, which is how one person
         * inherits another's account.
         */
        @Test
        void shouldFailWhenSubjectClaimIsAbsent() {

            final Map<String, Object> claims = Map.of(EMAIL_CLAIM, EMAIL);

            assertThatThrownBy(() -> FederatedIdentityFactory.from(PROVIDER, SUBJECT_CLAIM, claims))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(SUBJECT_CLAIM);
        }

        /** A blank subject is treated as absent rather than as an identifier. */
        @Test
        void shouldFailWhenSubjectClaimIsBlank() {

            final Map<String, Object> claims = Map.of(SUBJECT_CLAIM, "   ");

            assertThatThrownBy(() -> FederatedIdentityFactory.from(PROVIDER, SUBJECT_CLAIM, claims))
                .isInstanceOf(IllegalStateException.class);
        }

        /**
         * A whole-number subject is written out in decimal. GitHub's default
         * subject claim is {@code id}, a JSON number, and refusing it failed
         * every GitHub sign-in.
         */
        @Test
        void shouldReadSubjectWhenProviderReturnsIntegralNumber() {

            final Map<String, Object> claims = Map.of(GITHUB_SUBJECT_CLAIM, GITHUB_ID);

            final FederatedIdentity identity = FederatedIdentityFactory.from(GITHUB, GITHUB_SUBJECT_CLAIM, claims);

            assertThat(identity.key()).isEqualTo(GITHUB + KEY_SEPARATOR + GITHUB_ID);
        }

        /** A subject beyond the range of an int is still written out exactly. */
        @Test
        void shouldReadSubjectWhenProviderReturnsLongNumber() {

            final Map<String, Object> claims = Map.of(GITHUB_SUBJECT_CLAIM, LARGE_ID);

            final FederatedIdentity identity = FederatedIdentityFactory.from(GITHUB, GITHUB_SUBJECT_CLAIM, claims);

            assertThat(identity.subject()).isEqualTo(Long.toString(LARGE_ID));
        }

        /** A big-decimal whole number is written out without an exponent. */
        @Test
        void shouldReadSubjectWhenProviderReturnsWholeDecimal() {

            final Map<String, Object> claims = Map.of(GITHUB_SUBJECT_CLAIM, new BigDecimal("1E+3"));

            final FederatedIdentity identity = FederatedIdentityFactory.from(GITHUB, GITHUB_SUBJECT_CLAIM, claims);

            assertThat(identity.subject()).isEqualTo("1000");
        }

        /**
         * A fractional subject is refused: the same value has several decimal
         * renderings, so it cannot be a stable key.
         */
        @Test
        void shouldFailWhenSubjectClaimIsFractional() {

            final Map<String, Object> claims = Map.of(GITHUB_SUBJECT_CLAIM, 12.5d);

            assertThatThrownBy(() -> FederatedIdentityFactory.from(GITHUB, GITHUB_SUBJECT_CLAIM, claims))
                .isInstanceOf(IllegalStateException.class);
        }

        /** A structured subject identifies nothing and is refused. */
        @Test
        void shouldFailWhenSubjectClaimIsStructured() {

            final Map<String, Object> claims = Map.of(SUBJECT_CLAIM, Map.of(SUBJECT_CLAIM, SUBJECT));

            assertThatThrownBy(() -> FederatedIdentityFactory.from(PROVIDER, SUBJECT_CLAIM, claims))
                .isInstanceOf(IllegalStateException.class);
        }
    }

    /** Tests over the address, which a linker may choose to match on. */
    @Nested
    class Email {

        /** A verified address is carried through with its verified flag. */
        @Test
        void shouldReportVerifiedWhenProviderSaysSo() {

            final Map<String, Object> claims = new LinkedHashMap<>();
            claims.put(SUBJECT_CLAIM, SUBJECT);
            claims.put(EMAIL_CLAIM, EMAIL);
            claims.put("email_verified", true);

            final FederatedIdentity identity = FederatedIdentityFactory.from(PROVIDER, SUBJECT_CLAIM, claims);

            assertThat(identity).extracting(FederatedIdentity::email, FederatedIdentity::emailVerified)
                .containsExactly(EMAIL, true);
        }

        /**
         * An unstated verification reads as unverified, so a linker matching on
         * an address never treats a silent provider as an assertion.
         */
        @Test
        void shouldReportUnverifiedWhenProviderIsSilent() {

            final Map<String, Object> claims = new LinkedHashMap<>();
            claims.put(SUBJECT_CLAIM, SUBJECT);
            claims.put(EMAIL_CLAIM, EMAIL);

            final FederatedIdentity identity = FederatedIdentityFactory.from(PROVIDER, SUBJECT_CLAIM, claims);

            assertThat(identity.emailVerified()).isFalse();
        }

        /** An omitted address is null rather than empty text. */
        @Test
        void shouldLeaveEmailNullWhenProviderOmitsIt() {

            final Map<String, Object> claims = Map.of(SUBJECT_CLAIM, SUBJECT);

            final FederatedIdentity identity = FederatedIdentityFactory.from(PROVIDER, SUBJECT_CLAIM, claims);

            assertThat(identity.email()).isNull();
        }

        /** A blank address is treated as absent, not as a matchable value. */
        @Test
        void shouldTreatBlankEmailAsAbsent() {

            final Map<String, Object> claims = new LinkedHashMap<>();
            claims.put(SUBJECT_CLAIM, SUBJECT);
            claims.put(EMAIL_CLAIM, "");

            final FederatedIdentity identity = FederatedIdentityFactory.from(PROVIDER, SUBJECT_CLAIM, claims);

            assertThat(identity.email()).isNull();
        }
    }

    /** Tests over the claim map the identity carries. */
    @Nested
    class Claims {

        /** Every claim is preserved, so a linker can read provider-specific ones. */
        @Test
        void shouldCarryEveryClaimWhenProviderReturnsExtras() {

            final Map<String, Object> claims = new LinkedHashMap<>();
            claims.put(SUBJECT_CLAIM, SUBJECT);
            claims.put(HOSTED_DOMAIN_CLAIM, DOMAIN);

            final FederatedIdentity identity = FederatedIdentityFactory.from(PROVIDER, SUBJECT_CLAIM, claims);

            assertThat(identity.claims()).containsEntry(HOSTED_DOMAIN_CLAIM, DOMAIN);
        }

        /** A custom subject claim is honoured, as GitHub's numeric id needs. */
        @Test
        void shouldReadSubjectFromConfiguredClaimWhenProviderUsesAnother() {

            final Map<String, Object> claims = Map.of(GITHUB_SUBJECT_CLAIM, NUMERIC_ID);

            final FederatedIdentity identity = FederatedIdentityFactory.from(GITHUB, GITHUB_SUBJECT_CLAIM, claims);

            assertThat(identity.key()).isEqualTo(GITHUB + KEY_SEPARATOR + NUMERIC_ID);
        }
    }
}
