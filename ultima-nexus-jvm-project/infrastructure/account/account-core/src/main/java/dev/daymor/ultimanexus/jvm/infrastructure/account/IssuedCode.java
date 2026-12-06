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

import java.time.Duration;
import java.util.Objects;

/**
 * A freshly issued one-time code: the only moment the secret exists outside the mail that carries it.
 *
 * <p>
 * The secret does not appear in {@link #toString()}.
 * </p>
 *
 * {@snippet :
 *
 * IssuedCode issued = new IssuedCode(secret, Duration.ofMinutes(30));
 * }
 *
 * @param  secret   the code to send.
 * @param  validFor how long it works.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record IssuedCode(String secret, Duration validFor) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param secret   the code.
     * @param validFor how long it works.
     */
    public IssuedCode {

        Objects.requireNonNull(secret, "secret");
        Objects.requireNonNull(validFor, "validFor");
    }

    @Override
    public String toString() {

        return "IssuedCode[validFor=" + validFor + "]";
    }
}
