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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Vendor-neutral identity as an external provider asserted it.
 *
 * <p>
 * What a provider returns is an <em>assertion about a person</em>, not an
 * account: it says "Google's subject {@code 1043…} signed in, and the address
 * on that Google account is {@code x@example.com}". Whether the application
 * has an account for that person, and what it is allowed to do, is the
 * application's opinion — which is why this record carries no roles and is
 * handed to a {@link FederatedAccountLinker} to become a {@link Principal}.
 * </p>
 *
 * <p>
 * The pair that identifies the person is {@code (provider, subject)} and not
 * the email address. An email is re-assignable at most providers and
 * unverified at some, so treating it as the key lets whoever controls an
 * address inherit an account. {@link #emailVerified()} carries the provider's
 * own claim about it precisely so a linker can refuse to match on an address
 * the provider has not verified.
 * </p>
 *
 * {@snippet :
 *
 * FederatedIdentity identity
 *     = new FederatedIdentity("google", "104397823409128374", "alice@example.com", true, "Alice", Map.of());
 *
 * String key = identity.key(); // "google:104397823409128374"
 * }
 *
 * @param  provider      The registration the identity came from, matching the
 *                       {@code registrationId} it was configured under (for
 *                       example {@code google}). Never empty.
 * @param  subject       The provider's own stable identifier for the person.
 *                       Never empty.
 * @param  email         The address the provider asserted, or {@code null}
 *                       when it asserted none.
 * @param  emailVerified Whether the provider stated it has verified that
 *                       address. {@code false} whenever it is unstated.
 * @param  name          The display name the provider asserted, or
 *                       {@code null} when it asserted none.
 * @param  claims        Every claim the provider returned, insertion-ordered.
 * @author               Malcolm Rozé
 * @see                  FederatedAccountLinker
 * @see                  Principal
 * @since                0.9.0
 */
public record FederatedIdentity(
    String provider, String subject, @Nullable String email, boolean emailVerified, @Nullable String name,
    Map<String, Object> claims) {

    /** Separates the provider from the subject in {@link #key()}. */
    private static final String KEY_SEPARATOR = ":";

    /**
     * Canonical constructor rejecting an unusable provider or subject and
     * copying the claims to an order-preserving immutable view.
     *
     * @param  provider                 The originating registration.
     * @param  subject                  The provider's identifier for the
     *                                  person.
     * @param  email                    The asserted address, or {@code null}.
     * @param  emailVerified            Whether the provider verified it.
     * @param  name                     The asserted display name, or
     *                                  {@code null}.
     * @param  claims                   Every returned claim.
     * @throws IllegalArgumentException When the provider or the subject is
     *                                  blank, since neither can identify
     *                                  anyone.
     */
    public FederatedIdentity {

        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(claims, "claims");

        if (provider.isBlank()) {

            throw new IllegalArgumentException("A federated identity needs the provider it came from.");
        }

        if (subject.isBlank()) {

            throw new IllegalArgumentException(
                "A federated identity needs the provider's subject: it is what identifies the person across "
                    + "sign-ins, and an email address cannot replace it.");
        }
        claims = Collections.unmodifiableMap(new LinkedHashMap<>(claims));
    }

    /**
     * The stable key for this identity, as {@code provider:subject}.
     *
     * <p>
     * Suitable as the stored link between an account and the provider that
     * authenticates it, because both halves are needed: two providers may
     * hand out the same subject value, and the same person at two providers
     * is two identities until the application decides otherwise.
     * </p>
     *
     * {@snippet :
     *
     * // Stored on the account row, so the next sign-in finds it again.
     * account.setFederatedKey(identity.key());
     * }
     *
     * @return The provider-qualified key.
     */
    public String key() {

        return provider + KEY_SEPARATOR + subject;
    }
}
