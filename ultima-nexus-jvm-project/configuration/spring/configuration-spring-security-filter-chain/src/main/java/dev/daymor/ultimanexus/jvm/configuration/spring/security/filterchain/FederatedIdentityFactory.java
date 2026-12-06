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
import java.math.BigInteger;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;

/**
 * Reads a provider's claim map into a {@link FederatedIdentity}.
 *
 * <p>
 * Kept free of every Spring Security OAuth2 type so it can be unit-tested
 * against a plain map — which is what the providers disagree about, and the
 * only part of federated sign-in with enough variation to be worth testing on
 * its own.
 * </p>
 *
 * {@snippet :
 *
 * FederatedIdentity identity = FederatedIdentityFactory.from("google", "sub", claims);
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedIdentity
 * @since  0.9.0
 */
public final class FederatedIdentityFactory {

    /** The OIDC claim carrying the address. */
    private static final String EMAIL_CLAIM = "email";

    /** The OIDC claim stating whether the provider verified the address. */
    private static final String EMAIL_VERIFIED_CLAIM = "email_verified";

    /** The OIDC claim carrying the display name. */
    private static final String NAME_CLAIM = "name";

    /**
     * The number types a JSON parser produces for an integral value, which a
     * provider may use as its identifier for the person.
     */
    private static final Set<Class<?>> INTEGRAL_TYPES
        = Set.of(Byte.class, Short.class, Integer.class, Long.class, BigInteger.class);

    private FederatedIdentityFactory() {

        // Not instantiable
    }

    /**
     * Builds the neutral identity from what a provider returned.
     *
     * @param  registrationId        The registration the person signed in
     *                               through.
     * @param  subjectClaim          The claim holding the provider's
     *                               identifier for the person, as the
     *                               registration configured it.
     * @param  claims                Every claim the provider returned.
     * @return                       The neutral identity.
     * @throws IllegalStateException When the configured subject claim is
     *                               absent, empty, fractional or
     *                               structured, because the flow then
     *                               has nothing stable to identify anyone by
     *                               and continuing would link a sign-in to
     *                               whatever attribute happened to be
     *                               present.
     */
    public static FederatedIdentity from(
        final String registrationId, final String subjectClaim, final Map<String, Object> claims) {

        final String subject = subjectText(claims.get(subjectClaim));

        if (subject == null) {

            throw new IllegalStateException("The '"
                + registrationId
                + "' provider returned no usable '"
                + subjectClaim
                + "' claim (it must be non-blank text or a whole number), so the person who signed in cannot "
                + "be identified. Set the registration's user-name-attribute to a claim the provider actually "
                + "returns.");
        }

        return new FederatedIdentity(registrationId, subject, text(claims.get(EMAIL_CLAIM)),
            Boolean.TRUE.equals(claims.get(EMAIL_VERIFIED_CLAIM)), text(claims.get(NAME_CLAIM)), claims);
    }

    /**
     * The subject claim as text, or {@code null}.
     *
     * <p>
     * Wider than {@link #text(Object)} because several providers identify a
     * person by a number: GitHub's default subject claim is {@code id}, a
     * JSON number. A whole number has one canonical decimal form, so it is a
     * stable key once written out. A fractional number does not — the same
     * value may be rendered with or without trailing digits — and a
     * structured value identifies nothing, so both stay refused.
     * </p>
     *
     * @param  value The subject claim's value.
     * @return       The subject, or {@code null} when it is absent, blank,
     *               fractional or structured.
     */
    @Nullable
    private static String subjectText(final @Nullable Object value) {

        if (value != null && INTEGRAL_TYPES.contains(value.getClass())) {

            return value.toString();
        }

        if (value instanceof final BigDecimal decimal && decimal.scale() <= 0) {

            return decimal.toPlainString();
        }

        return text(value);
    }

    /**
     * The value as non-blank text, or {@code null}.
     *
     * <p>
     * A blank claim is treated as absent: a provider returning an empty string
     * has asserted nothing, and carrying it forward would make an empty address
     * look like a real one to a linker matching on it.
     * </p>
     *
     * @param  value The claim value.
     * @return       The text, or {@code null} when absent or blank.
     */
    @Nullable
    private static String text(final @Nullable Object value) {

        if (!(value instanceof final String string) || string.isBlank()) {

            return null;
        }

        return string;
    }
}
