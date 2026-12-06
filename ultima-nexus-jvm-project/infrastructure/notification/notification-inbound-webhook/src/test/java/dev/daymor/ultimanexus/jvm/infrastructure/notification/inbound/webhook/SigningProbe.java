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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.inbound.webhook;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Signs a body the way a provider would, so the receiver tests can present
 * a genuine signature without depending on the verifier they exercise.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SigningProbe {

    /** The MAC algorithm providers sign webhook bodies with. */
    private static final String ALGORITHM = "HmacSHA256";

    /** The shared signing secret. */
    private final byte[] secret;

    SigningProbe(final String signingSecret) {

        this.secret = signingSecret.getBytes(StandardCharsets.UTF_8);
    }

    String sign(final byte[] body) {

        try {

            final Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret, ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(body));
        } catch (final GeneralSecurityException cause) {

            throw new IllegalStateException("The probe could not sign the body.", cause);
        }
    }
}
