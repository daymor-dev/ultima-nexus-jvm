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

import java.time.Instant;
import java.util.Objects;

/**
 * One identity an account signs in with at a provider, as its owner sees it listed.
 *
 * {@snippet :
 *
 * ProviderLink google = new ProviderLink("google", "google:1084417", Instant.parse("2026-10-01T09:00:00Z"), true);
 * }
 *
 * @param  provider  the provider's name.
 * @param  key       the identity's key: the provider and the provider's subject.
 * @param  linkedAt  when the identity was linked.
 * @param  removable whether removing the provider now would leave the account another way to sign in: a password, or a
 *                   link
 *                   to a different provider.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record ProviderLink(String provider, String key, Instant linkedAt, boolean removable) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param provider  the provider's name.
     * @param key       the identity's key.
     * @param linkedAt  when it was linked.
     * @param removable whether it can be removed now.
     */
    public ProviderLink {

        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(linkedAt, "linkedAt");
    }
}
