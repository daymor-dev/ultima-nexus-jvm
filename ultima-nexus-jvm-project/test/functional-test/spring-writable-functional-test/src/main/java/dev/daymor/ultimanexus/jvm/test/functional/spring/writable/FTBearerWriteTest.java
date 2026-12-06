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

package dev.daymor.ultimanexus.jvm.test.functional.spring.writable;

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestResult;

/**
 * Functional test interface for the cross-site request forgery property of a secured create: a state-changing
 * request is accepted because of the bearer token it carries, and refused when it carries only what a browser
 * attaches by itself.
 *
 * <p>
 * The two tests send the <em>same valid body</em> and differ only in credentials, which is what tells a credential
 * refusal (authentication, or the anti-forgery filter) from an ownership or validation refusal of the body: the
 * request with the bearer token of the owning principal is accepted with a 2xx status, so the identical request
 * without it can only be refused for want of a credential. The suite holds on every chain, so nothing in it is
 * conditional on how the application configured CSRF:
 * </p>
 * <ul>
 * <li>A stateless bearer-token chain switches CSRF off (CSRF defends cookie-session clients, not token APIs): the
 * cookie-only request is unauthenticated, so it is answered 401 (or 403 by CORS).</li>
 * <li>A chain that keeps a session carries the CSRF filter: the cookie-only request is answered 403 for the missing
 * anti-forgery token, while the bearer request is never asked for one.</li>
 * </ul>
 *
 * <p>
 * What tells the refusal of the credential from a refusal of the body is the problem document's {@code code}. The
 * security chain answers 401 from its entry point and 403 from the access-denied handler (the anti-forgery filter
 * included) with an {@code application/problem+json} document whose code is {@code authentication_required} or
 * {@code access_denied}; a CORS rejection carries no problem document at all. The application's own refusals, such
 * as an ownership or validation failure, are problem documents with another code. The test accepts a refusal
 * without a problem document or with one of the chain's two codes, so a request that reached the controller and was
 * refused for its content fails it.
 * </p>
 *
 * <p>
 * The generator mixes this suite in only for a {@code @Secured} entity that exposes {@code save}. Whether the chain
 * carries the CSRF filter is decided when the application starts, by its configured policy and by whether an
 * interactive sign-in gives it a session, none of which the entity's annotations carry; that is why the suite
 * asserts the outcome common to both rather than choosing at generation time.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTSaveTest
 * @since  0.9.0
 */
public interface FTBearerWriteTest extends FTWritableTestBase {

    /** An origin no application serves, as a forged cross-site request carries. */
    String FORGED_ORIGIN = "https://attacker.example";

    /** The code of the chain's 401 problem document. */
    String CHAIN_AUTHENTICATION_CODE = "authentication_required";

    /** The code of the chain's 403 problem document. */
    String CHAIN_ACCESS_DENIED_CODE = "access_denied";

    /** The ambient cookies a browser would attach to a forged request. */
    String FORGED_COOKIES = "JSESSIONID=forged; XSRF-TOKEN=forged";

    @Test
    @DisplayName("Should accept a create carrying the owner's bearer token and no anti-forgery token")
    default void shouldAcceptBearerAuthenticatedCreateWithoutAntiForgeryToken() {

        requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidInputJson())
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
    }

    @Test
    @DisplayName("Should refuse the same create when it carries only ambient credentials from another origin")
    default void shouldRefuseSameCreateCarryingOnlyAmbientCredentials() {

        final HttpTestResult<byte[]> refusal = getClient().post()
            .uri(getBasePath())
            .header(HttpHeaders.ORIGIN, FORGED_ORIGIN)
            .header("Sec-Fetch-Site", "cross-site")
            .header(HttpHeaders.COOKIE, FORGED_COOKIES)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidInputJson())
            .exchange()
            .expectBody()
            .returnResult();
        final HttpStatusCode status = refusal.getStatus();
        final MediaType contentType = refusal.getResponseHeaders().getContentType();

        Assertions.assertTrue(
            status.value() == HttpStatus.UNAUTHORIZED.value() || status.value() == HttpStatus.FORBIDDEN.value(),
            "a request with no bearer token must be refused as unauthenticated or forged, was " + status.value());
        final boolean problemDocument
            = contentType != null && contentType.isCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);

        Assertions.assertTrue(!problemDocument || carriesChainCode(refusal.getResponseBody()),
            "the refusal comes from the security chain, whose problem document carries the code "
                + CHAIN_AUTHENTICATION_CODE
                + " or "
                + CHAIN_ACCESS_DENIED_CODE
                + "; another problem document would mean the request reached the controller and was refused for its "
                + "content, was "
                + contentType);
    }

    /**
     * Whether a problem document carries one of the security chain's two codes.
     *
     * @param  body The response body, possibly {@code null}.
     * @return      {@code true} when the code member is {@code authentication_required} or {@code access_denied}.
     */
    private static boolean carriesChainCode(final byte @Nullable [] body) {

        if (body == null) {

            return false;
        }

        final String text = new String(body, StandardCharsets.UTF_8);

        return Stream.of(CHAIN_AUTHENTICATION_CODE, CHAIN_ACCESS_DENIED_CODE)
            .anyMatch(code -> text.contains("\"code\":\"" + code + "\""));
    }
}
