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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.time.Instant;
import java.util.Objects;

/**
 * One identity an account signs in with at a provider, and since when.
 *
 * <p>
 * The key is the provider and the provider's subject, as the link was made; it is opaque to the account's owner.
 * </p>
 *
 * {@snippet :
 *
 * LinkedProvider google = new LinkedProvider("google", "google:1084417", Instant.parse("2026-10-01T09:00:00Z"));
 * }
 *
 * @param  provider the provider's name, as it was linked.
 * @param  key      the identity's key.
 * @param  linkedAt when the identity was linked.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record LinkedProvider(String provider, String key, Instant linkedAt) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param provider the provider's name.
     * @param key      the identity's key.
     * @param linkedAt when it was linked.
     */
    public LinkedProvider {

        Objects.requireNonNull(provider, "provider");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(linkedAt, "linkedAt");
    }
}
