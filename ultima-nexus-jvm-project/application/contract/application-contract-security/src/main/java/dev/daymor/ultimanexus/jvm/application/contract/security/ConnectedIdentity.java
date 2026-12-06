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

import java.time.Instant;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A provider identity attached to an account, as the account's owner sees it
 * listed.
 *
 * <p>
 * What broker mode answers a signed-in client asking which providers open its
 * account: enough to draw one row per provider — which provider, which of the
 * person's accounts there, and since when — and to offer removing it. The
 * {@code (provider, subject)} pair is the identity; the address and the date
 * are shown when the application kept them.
 * </p>
 *
 * {@snippet :
 *
 * ConnectedIdentity github = new ConnectedIdentity("github", "583231", "alice@example.com", link.createdAt());
 * }
 *
 * @param  provider    The registration the identity belongs to, such as
 *                     {@code github}. Never blank.
 * @param  subject     The provider's identifier for the person. Never blank.
 * @param  email       The address the provider asserted when the identity was
 *                     attached, or {@code null} when none is kept.
 * @param  connectedAt When the identity was attached, or {@code null} when
 *                     the application does not record it.
 * @author             Malcolm Rozé
 * @see                FederatedConnector
 * @see                ReactiveFederatedConnector
 * @since              0.9.0
 */
public record ConnectedIdentity(
    String provider, String subject, @Nullable String email, @Nullable Instant connectedAt) {

    /**
     * Canonical constructor rejecting an identity nobody could recognise.
     *
     * @param  provider                 The registration the identity belongs
     *                                  to.
     * @param  subject                  The provider's identifier for the
     *                                  person.
     * @param  email                    The kept address, or {@code null}.
     * @param  connectedAt              When it was attached, or {@code null}.
     * @throws IllegalArgumentException When the provider or the subject is
     *                                  blank.
     */
    public ConnectedIdentity {

        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(subject, "subject");

        if (provider.isBlank() || subject.isBlank()) {

            throw new IllegalArgumentException(
                "A connected identity needs both its provider and the provider's subject for the person.");
        }
    }
}
