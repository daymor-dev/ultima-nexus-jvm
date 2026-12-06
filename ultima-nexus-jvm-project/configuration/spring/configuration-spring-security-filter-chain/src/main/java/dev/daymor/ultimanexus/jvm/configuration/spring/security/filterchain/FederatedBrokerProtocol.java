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

import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIntent;

/**
 * The stack-neutral rules of broker mode: what a start request must carry,
 * what a redemption must carry, and when a kept hand-off answers a
 * redemption.
 *
 * <p>
 * Shared by the servlet and reactive peers so both refuse exactly the same
 * requests. The parameter names are OAuth 2.0's own (RFC 6749 §4.1, RFC 7636
 * §4.3), so an off-the-shelf native OAuth library can drive the flow.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FederatedBrokerProtocol {

    /** The client's id. */
    static final String CLIENT_ID = "client_id";

    /** The redirect URI. */
    static final String REDIRECT_URI = "redirect_uri";

    /** The client's {@code state}. */
    static final String STATE = "state";

    /** The PKCE challenge. */
    static final String CODE_CHALLENGE = "code_challenge";

    /** The PKCE challenge method. */
    static final String CODE_CHALLENGE_METHOD = "code_challenge_method";

    /** What the round trip is for: {@link #SIGN_IN} unless stated. */
    static final String INTENT = "intent";

    /** The {@code intent} value of a sign-in. */
    static final String SIGN_IN = "sign_in";

    /** The {@code intent} value of a connection. */
    static final String CONNECT = "connect";

    /** The grant type of a redemption. */
    static final String GRANT_TYPE = "grant_type";

    /** The only grant type a redemption uses. */
    static final String AUTHORIZATION_CODE = "authorization_code";

    /** The one-time code. */
    static final String CODE = "code";

    /** The PKCE verifier. */
    static final String CODE_VERIFIER = "code_verifier";

    /** A malformed request (RFC 6749 §4.1.2.1, §5.2). */
    static final String INVALID_REQUEST = "invalid_request";

    /** A code that is unknown, spent, expired or not the caller's (RFC 6749 §5.2). */
    static final String INVALID_GRANT = "invalid_grant";

    /** A grant type other than the authorization code (RFC 6749 §5.2). */
    static final String UNSUPPORTED_GRANT_TYPE = "unsupported_grant_type";

    /** The person declined at the provider (RFC 6749 §4.1.2.1). */
    static final String ACCESS_DENIED = "access_denied";

    /** The sign-in could not be completed for another reason (RFC 6749 §4.1.2.1). */
    static final String SERVER_ERROR = "server_error";

    /** The number of values a parameter may carry: RFC 6749 §3.1 forbids repeating one. */
    private static final int SINGLE_VALUE = 1;

    private FederatedBrokerProtocol() {

        // Not instantiable
    }

    /**
     * Decides what a start request is answered with.
     *
     * <p>
     * A client or redirect URI that cannot be trusted is refused without a
     * redirect: RFC 6749 §4.1.2.1 forbids sending the browser to a redirect
     * URI that was not validated, since that turns the server into an open
     * redirector. Everything else wrong is reported to the validated redirect
     * URI, where the client can tell the person.
     * </p>
     *
     * @param  provider       The registration the client named.
     * @param  parameters     The request's query parameters.
     * @param  policy         The registered redirect URIs.
     * @param  providerKnown  Whether the registration exists.
     * @param  connectOffered Whether connecting a provider is installed.
     * @return                The decision.
     */
    static Start start(
        final String provider, final Parameters parameters, final FederatedRedirectPolicy policy,
        final boolean providerKnown, final boolean connectOffered) {

        final Target target = targetOf(parameters, policy);

        if (target == null) {

            return new Start.Refused();
        }
        final String challenge = parameters.single(CODE_CHALLENGE);
        final FederatedIntent intent = intentOf(parameters.valuesOf(INTENT));

        if (challenge == null
            || intent == null
            || !providerKnown
            || !isS256(challenge, parameters)
            || !isOffered(intent, connectOffered)) {

            return new Start.Declined(target.errorRedirect(INVALID_REQUEST));
        }

        return new Start.Accepted(new FederatedBrokerRequest(provider, intent, target.clientId(), target.redirectUri(),
            target.state(), challenge));
    }

    /**
     * Reads a redemption request.
     *
     * <p>
     * A code is not checked for shape here: one that was never issued is
     * simply not found, and is answered like a spent one.
     * </p>
     *
     * @param  parameters The request's form parameters.
     * @return            The redemption, or the error code refusing it.
     */
    static Redemption redemption(final Parameters parameters) {

        final String grantType = parameters.single(GRANT_TYPE);
        final String code = parameters.single(CODE);
        final String clientId = parameters.single(CLIENT_ID);
        final String redirectUri = parameters.single(REDIRECT_URI);
        final String verifier = parameters.single(CODE_VERIFIER);

        if (grantType == null || code == null || clientId == null || redirectUri == null || verifier == null) {

            return new Redemption.Invalid(INVALID_REQUEST);
        }

        if (!AUTHORIZATION_CODE.equals(grantType)) {

            return new Redemption.Invalid(UNSUPPORTED_GRANT_TYPE);
        }

        return new Redemption.Valid(code, clientId, redirectUri, verifier);
    }

    /**
     * Whether a kept hand-off answers a redemption.
     *
     * <p>
     * Every check must pass: the code has not expired, it was issued to this
     * client, for this redirect URI and for this intent, and the verifier
     * proves the challenge it was issued against. The hand-off is spent
     * whatever the answer.
     * </p>
     *
     * @param  handoff    The hand-off the code was kept under.
     * @param  redemption The redemption presenting the code.
     * @param  intent     What the endpoint redeems for.
     * @param  now        The instant of the redemption.
     * @return            {@code true} when the redemption may proceed.
     */
    static boolean answers(
        final FederatedHandoff handoff, final Redemption.Valid redemption, final FederatedIntent intent,
        final Instant now) {

        return refusalOf(handoff, redemption, intent, now) == null;
    }

    /**
     * Why a kept hand-off does not answer a redemption, for the server's log.
     *
     * @param  handoff    The hand-off the code was kept under.
     * @param  redemption The redemption presenting the code.
     * @param  intent     What the endpoint redeems for.
     * @param  now        The instant of the redemption.
     * @return            The first check that failed, or {@code null} when
     *                    the redemption may proceed.
     */
    static @Nullable String refusalOf(
        final FederatedHandoff handoff, final Redemption.Valid redemption, final FederatedIntent intent,
        final Instant now) {

        final Map<String, Boolean> checks = new LinkedHashMap<>();
        checks.put("the code has expired", !handoff.isExpiredAt(now));
        checks.put("the code was issued for another intent", handoff.intent() == intent);
        checks.put("the code was issued to another client", handoff.clientId().equals(redemption.clientId()));
        checks.put("the code was sent to another redirect URI", handoff.redirectUri().equals(redemption.redirectUri()));
        checks.put("the verifier does not prove the challenge",
            ProofKey.verifies(redemption.verifier(), handoff.codeChallenge()));

        return checks.entrySet()
            .stream()
            .filter(check -> !check.getValue())
            .map(Map.Entry::getKey)
            .findFirst()
            .orElse(null);
    }

    /**
     * The client, redirect URI and {@code state} of a start request, or
     * {@code null} when they cannot be trusted enough to redirect to.
     *
     * @param  parameters The request's query parameters.
     * @param  policy     The registered redirect URIs.
     * @return            Where to answer the request.
     */
    private static @Nullable Target targetOf(final Parameters parameters, final FederatedRedirectPolicy policy) {

        final String clientId = parameters.single(CLIENT_ID);
        final String redirectUri = parameters.single(REDIRECT_URI);
        final String state = parameters.single(STATE);

        if (clientId == null || redirectUri == null || state == null) {

            return null;
        }

        if (!policy.allows(clientId, redirectUri) || !ProofKey.isState(state)) {

            return null;
        }

        return new Target(clientId, redirectUri, state);
    }

    /**
     * Whether a challenge is a well-formed {@code S256} one, stated as such.
     *
     * @param  challenge  The challenge sent.
     * @param  parameters The request's query parameters.
     * @return            {@code true} when it may be kept.
     */
    private static boolean isS256(final String challenge, final Parameters parameters) {

        return ProofKey.isChallenge(challenge) && ProofKey.S256.equals(parameters.single(CODE_CHALLENGE_METHOD));
    }

    /**
     * Whether the application offers what the request is for.
     *
     * @param  intent         What the request is for.
     * @param  connectOffered Whether connecting a provider is installed.
     * @return                {@code false} for a connection nothing can
     *                        complete.
     */
    private static boolean isOffered(final FederatedIntent intent, final boolean connectOffered) {

        return intent == FederatedIntent.SIGN_IN || connectOffered;
    }

    /**
     * The intent a start request states, or {@code null} when it states one
     * that is unknown or repeated.
     *
     * @param  values The {@code intent} values sent.
     * @return        The intent.
     */
    private static @Nullable FederatedIntent intentOf(final List<String> values) {

        if (values.isEmpty()) {

            return FederatedIntent.SIGN_IN;
        }

        if (values.size() > SINGLE_VALUE) {

            return null;
        }

        return switch (values.getFirst()) {

            case SIGN_IN -> FederatedIntent.SIGN_IN;
            case CONNECT -> FederatedIntent.CONNECT;
            default -> null;
        };
    }

    /**
     * A validated place to answer a start request.
     *
     * @param clientId    The client.
     * @param redirectUri The redirect URI, allowed for the client.
     * @param state       The client's {@code state}.
     */
    private record Target(String clientId, String redirectUri, String state) {

        /**
         * The redirect reporting an error.
         *
         * @param  error The OAuth error code.
         * @return       The redirect.
         */
        URI errorRedirect(final String error) {

            return FederatedBrokerRequest.redirect(redirectUri, FederatedBrokerRequest.ERROR_PARAMETER, error, state);
        }
    }

    /**
     * A request's parameters, read the same way on both stacks.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @FunctionalInterface
    interface Parameters {

        /**
         * Every value sent for a parameter.
         *
         * @param  name The parameter.
         * @return      Its values, empty when it was not sent.
         */
        List<String> valuesOf(String name);

        /**
         * The value of a parameter sent exactly once.
         *
         * @param  name The parameter.
         * @return      The value, or {@code null} when it was not sent, sent
         *              blank, or sent more than once.
         */
        default @Nullable String single(final String name) {

            final List<String> values = valuesOf(name);

            if (values.size() != SINGLE_VALUE || values.getFirst().isBlank()) {

                return null;
            }

            return values.getFirst();
        }
    }

    /**
     * What a start request is answered with.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    sealed interface Start {

        /** The client or redirect URI cannot be trusted: {@code 400}, and no redirect. */
        record Refused() implements Start {}

        /**
         * The request is unusable, and the validated redirect URI is told so.
         *
         * @param redirect Where the browser is sent with the error.
         */
        record Declined(URI redirect) implements Start {}

        /**
         * The request is kept, and the browser goes on to the provider.
         *
         * @param request The request to keep for the round trip.
         */
        record Accepted(FederatedBrokerRequest request) implements Start {}
    }

    /**
     * What a redemption request carries.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    sealed interface Redemption {

        /**
         * A well-formed redemption.
         *
         * @param code        The one-time code.
         * @param clientId    The client presenting it.
         * @param redirectUri The redirect URI it was received on.
         * @param verifier    The PKCE verifier.
         */
        record Valid(String code, String clientId, String redirectUri, String verifier) implements Redemption {}

        /**
         * A redemption refused before any code is looked up.
         *
         * @param error The OAuth error code to answer with.
         */
        record Invalid(String error) implements Redemption {}
    }
}
