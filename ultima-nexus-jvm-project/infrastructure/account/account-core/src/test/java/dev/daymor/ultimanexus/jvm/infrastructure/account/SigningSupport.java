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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.security.SecureRandom;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Signs tokens and decodes them the way the resource server does, minus the expiry against the real clock, with a
 * key generated for the test run.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SigningSupport {

    /** The bytes of an HS256 key. */
    private static final int KEY_BYTES = 32;

    /** The decoder. */
    private final NimbusJwtDecoder decoder;

    /** The signer. */
    private final JwtEncoder signer;

    SigningSupport() {

        super();
        final byte[] bytes = new byte[KEY_BYTES];
        new SecureRandom().nextBytes(bytes);
        final SecretKey key = new SecretKeySpec(bytes, "HmacSHA256");

        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(token -> OAuth2TokenValidatorResult.success());
        this.signer = new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    JwtEncoder encoder() {

        return signer;
    }

    Jwt decode(final String accessToken) {

        return decoder.decode(accessToken);
    }
}
