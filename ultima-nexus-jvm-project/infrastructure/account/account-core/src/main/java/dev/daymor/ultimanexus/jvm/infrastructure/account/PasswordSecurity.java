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

import java.util.Objects;

/**
 * The rules a new password must meet and how it is stored.
 *
 * {@snippet :
 *
 * PasswordSecurity security
 *     = new PasswordSecurity(PasswordPolicy.withBundledBlocklist(), PasswordHashing.withDefaults());
 * }
 *
 * @param  policy  what a password must satisfy.
 * @param  hashing how it is hashed.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record PasswordSecurity(PasswordPolicy policy, PasswordHashing hashing) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param policy  the password policy.
     * @param hashing the password hashing.
     */
    public PasswordSecurity {

        Objects.requireNonNull(policy, "policy");
        Objects.requireNonNull(hashing, "hashing");
    }
}
