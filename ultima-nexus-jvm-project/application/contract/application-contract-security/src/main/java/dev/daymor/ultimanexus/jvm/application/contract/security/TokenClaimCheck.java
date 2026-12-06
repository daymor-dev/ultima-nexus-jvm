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

import java.util.Map;
import java.util.concurrent.Flow;

/**
 * One extra condition a presented access token must satisfy.
 *
 * <p>
 * Signature, expiry and issuer are the token's own business and the framework's
 * decoder already checks them. What it cannot check is anything that depends on
 * state outside the token — whether the session it belongs to has since been
 * ended, whether its subject is still active, whether the credential it was
 * issued against has been rotated. A self-contained token is fast precisely
 * because nothing is looked up, and that is also why a revocation cannot reach
 * it: the token keeps working for its full lifetime unless something asks.
 * </p>
 *
 * <p>
 * This is the seam for asking. An application contributes one of these as a bean
 * and the framework composes it into the decoder it already registers, so the
 * application does not replace the decoder — replacing it means re-deriving the
 * signing key, the algorithm and the standard validators, and getting any of
 * those subtly wrong is a security regression with no symptom.
 * </p>
 *
 * <p>
 * <strong>A claim written and never read is a promise the token does not keep.</strong>
 * A version claim stamped into every token, bumped on sign-out-everywhere and on
 * password change, revokes nothing until something compares it — and the window
 * in which a stolen token still works is exactly the access token's lifetime.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * TokenClaimCheck sessionGenerationStillCurrent(SignInStates states) {
 *
 *     return claims -> {
 *
 *         final Object subject = claims.get("sub");
 *         final Object version = claims.get("ver");
 *
 *         return JdkFlowAdapter.publisherToFlowPublisher(
 *             states.currentVersionOf(subject).map(current -> current.equals(version)).defaultIfEmpty(false));
 *     };
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    EntitySecurityContribution
 * @since  0.9.0
 */
@FunctionalInterface
public interface TokenClaimCheck {

    /**
     * Whether the presented token's claims are still acceptable.
     *
     * <p>
     * Reactive, because the answer ordinarily needs a lookup and the check runs on
     * an event loop that must not block. An implementation with a cached answer
     * simply completes immediately.
     * </p>
     *
     * <p>
     * A publisher that completes empty is treated as a refusal, not as an
     * abstention: a check that cannot reach the state it needs must not let the
     * request through, because "I could not tell" and "it is fine" are the two
     * outcomes a revocation check may never confuse.
     * </p>
     *
     * @param  claims The decoded, signature-verified claims.
     * @return        {@code true} when the token remains acceptable.
     */
    Flow.Publisher<Boolean> accepts(Map<String, Object> claims);

    /**
     * Why a refusal happened, for the {@code WWW-Authenticate} description.
     *
     * <p>
     * Deliberately vague by default: telling a caller which of several conditions
     * their token failed tells them what to try next. An application that has a
     * safe reason to be specific overrides it.
     * </p>
     *
     * @return The refusal description.
     */
    default String refusalDescription() {

        return "The token is no longer valid.";
    }
}
