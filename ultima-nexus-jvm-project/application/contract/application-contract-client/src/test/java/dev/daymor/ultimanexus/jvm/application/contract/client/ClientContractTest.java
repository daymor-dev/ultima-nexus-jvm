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

package dev.daymor.ultimanexus.jvm.application.contract.client;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the vendor-neutral typed-client contracts.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ClientContractTest {

    /** Sample logical service name. */
    private static final String SERVICE = "companies";

    /** Sample path template with a placeholder. */
    private static final String BY_ID = "/{id}";

    /** Sample path-variable name. */
    private static final String ID = "id";

    /** Sample header name. */
    private static final String AUTHORIZATION = "Authorization";

    /** Sample header value. */
    private static final String BEARER = "Bearer token";

    /** Sample query-parameter name. */
    private static final String SORT = "sort";

    /** Sample field name reused across value and error assertions. */
    private static final String NAME = "name";

    /** Sample OK status. */
    private static final int STATUS_OK = 200;

    /** Sample not-found status. */
    private static final int STATUS_NOT_FOUND = 404;

    /** Sample service-unavailable status. */
    private static final int STATUS_UNAVAILABLE = 503;

    /** Sample Retry-After delay in seconds. */
    private static final long RETRY_SECONDS = 120L;

    /** Sample short Retry-After delay in seconds. */
    private static final long SHORT_RETRY_SECONDS = 30L;

    /** Sample resumeAt extension value. */
    private static final String RESUME_AT = "2026-10-12T00:00:00Z";

    /** Sample problem code. */
    private static final String QUOTA_CODE = "ai_quota_exhausted";

    /** The code member name. */
    private static final String CODE = "code";

    /** Sample validation message. */
    private static final String BLANK_MESSAGE = "must not be blank";

    /** Sample constraint code. */
    private static final String NOT_BLANK = "NotBlank";

    /** Sample problem title. */
    private static final String INVALID = "Invalid";

    /** Sample extension member name. */
    private static final String TRACE_ID = "traceId";

    /** The instance member name. */
    private static final String INSTANCE = "instance";

    /** Sample instance URI. */
    private static final String INSTANCE_URI = "/companies/1";

    /** The resumeAt member name. */
    private static final String RESUME_KEY = "resumeAt";

    /** Sample no-content status. */
    private static final int STATUS_NO_CONTENT = 204;

    @Test
    void shouldBindPathVariableAndResponseTypeWhenRequestBuilt() {

        final UUID id = UUID.randomUUID();

        final ClientRequest request = ClientRequest.builder(ClientMethod.GET, SERVICE, BY_ID)
            .pathVariable(ID, id)
            .responseType(String.class)
            .build();

        assertThat(request.method()).isEqualTo(ClientMethod.GET);
        assertThat(request.service()).isEqualTo(SERVICE);
        assertThat(request.pathTemplate()).isEqualTo(BY_ID);
        assertThat(request.pathVariables()).containsExactly(Map.entry(ID, id.toString()));
        assertThat(request.responseType()).isEqualTo(String.class);
    }

    @Test
    void shouldSkipNullPathVariableAndQueryParameterWhenBuilt() {

        final ClientRequest request = ClientRequest.builder(ClientMethod.GET, SERVICE, "/")
            .pathVariable(ID, null)
            .queryParameter(SORT, null)
            .header(AUTHORIZATION, null)
            .build();

        assertThat(request.pathVariables()).isEmpty();
        assertThat(request.queryParameters()).isEmpty();
        assertThat(request.headers()).isEmpty();
    }

    @Test
    void shouldAccumulateRepeatedQueryParameterValuesInOrderWhenBuilt() {

        final ClientRequest request
            = ClientRequest.builder(ClientMethod.GET, SERVICE, "/").queryParameters(SORT, List.of(NAME, "age")).build();

        assertThat(request.queryParameters()).containsExactly(Map.entry(SORT, List.of(NAME, "age")));
    }

    @Test
    void shouldCopyEveryComponentWhenRebuiltFromExistingRequest() {

        final ClientRequest original = ClientRequest.builder(ClientMethod.PUT, SERVICE, BY_ID)
            .pathVariable(ID, "42")
            .queryParameter(SORT, NAME)
            .header(AUTHORIZATION, BEARER)
            .body("payload")
            .responseType(String.class)
            .build();

        final ClientRequest copy = original.toBuilder().build();

        assertThat(copy).isEqualTo(original);
    }

    @Test
    void shouldRejectNullMethodWhenRequestBuilt() {

        assertThatThrownBy(() -> ClientRequest.builder(null, SERVICE, BY_ID)).isInstanceOf(NullPointerException.class)
            .hasMessage("method");
    }

    @Test
    void shouldReportSuccessForTwoHundredStatusWhenResponseInspected() {

        final ClientResponse response = ClientResponse.of(STATUS_OK, "ok");

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.body()).isEqualTo("ok");
    }

    @Test
    void shouldReportFailureForFourHundredFourStatusWhenResponseInspected() {

        final ClientResponse response = ClientResponse.of(STATUS_NOT_FOUND, null);

        assertThat(response.isSuccess()).isFalse();
        assertThat(response.body()).isNull();
    }

    @Test
    void shouldAllowNullBodyWhenResponseCarriesNone() {

        final ClientResponse response = ClientResponse.of(STATUS_NO_CONTENT, null);

        assertThat(response.body()).isNull();
    }

    @Test
    void shouldCarryStatusAndProblemDetailWhenExceptionFromResponse() {

        final ClientProblemDetail problem
            = new ClientProblemDetail(null, "Not Found", STATUS_NOT_FOUND, null, null, List.of(), Map.of());

        final ClientException exception = new ClientException("missing", STATUS_NOT_FOUND, problem, null);

        assertThat(exception.status()).isEqualTo(STATUS_NOT_FOUND);
        assertThat(exception.problemDetail()).isSameAs(problem);
    }

    @Test
    void shouldLeaveStatusAndProblemDetailAbsentWhenTransportException() {

        final ClientException exception = new ClientException("connection refused", new IllegalStateException());

        assertThat(exception.status()).isNull();
        assertThat(exception.problemDetail()).isNull();
    }

    @Test
    void shouldDefensivelyCopyFieldErrorsWhenProblemDetailCreated() {

        final ClientProblemDetail problem = new ClientProblemDetail(null, "Validation Failed", STATUS_NOT_FOUND, null,
            null, List.of(new ClientProblemDetail.FieldError(NAME, BLANK_MESSAGE, NOT_BLANK)), Map.of());

        assertThat(problem.errors()).hasSize(1);
        assertThat(problem.errors().getFirst().field()).isEqualTo(NAME);
    }

    @Test
    void shouldExposeCodeExtensionsAndRetryAfterWhenProblemDecodedFromBody() {

        final ClientCodec codec = new ClientCodec() {

            @Override
            public String encode(final Object body) {

                return "";
            }

            @Override
            public <T> T decode(final String content, final Class<T> type) {

                return type.cast(Map.of("status", STATUS_UNAVAILABLE, CODE, QUOTA_CODE, RESUME_KEY, RESUME_AT));
            }

            @Override
            public <E> List<E> decodeList(final String content, final Class<E> elementType) {

                return List.of();
            }

            @Override
            public <E> ClientPage<E> decodePage(final String content, final Class<E> elementType) {

                return new ClientPage<>(List.of(), null);
            }
        };

        final ClientException exception = new ClientException("busy", STATUS_UNAVAILABLE,
            ClientProblemDetail.decode(codec, "{}"), ClientRetryAfter.parse("120"));

        assertThat(exception.problemCode()).isEqualTo(QUOTA_CODE);
        assertThat(exception.problemDetail().status()).isEqualTo(STATUS_UNAVAILABLE);
        assertThat(exception.problemDetail().extensions()).containsEntry(RESUME_KEY, RESUME_AT);
        assertThat(exception.retryAfter()).isEqualTo(Duration.ofSeconds(RETRY_SECONDS));
    }

    @Test
    void shouldReadFieldErrorsAndKeepUnknownMembersWhenProblemBuiltFromMembers() {

        final ClientProblemDetail problem = ClientProblemDetail.of(Map.of("title", INVALID, "errors",
            List.of(Map.of("field", NAME, "message", BLANK_MESSAGE, CODE, NOT_BLANK)), TRACE_ID, "t-1", INSTANCE,
            INSTANCE_URI));

        assertThat(problem.title()).isEqualTo(INVALID);
        assertThat(problem.errors())
            .containsExactly(new ClientProblemDetail.FieldError(NAME, BLANK_MESSAGE, NOT_BLANK));
        assertThat(problem.extensions()).containsOnlyKeys(TRACE_ID, INSTANCE);
        assertThat(problem.instance()).isEqualTo(INSTANCE_URI);
    }

    @Test
    void shouldParseSecondsAndRejectGarbageWhenRetryAfterRead() {

        assertThat(ClientRetryAfter.parse("30")).isEqualTo(Duration.ofSeconds(SHORT_RETRY_SECONDS));
        assertThat(ClientRetryAfter.parse("soon")).isNull();
        assertThat(ClientRetryAfter.parse(null)).isNull();
        assertThat(ClientRetryAfter.parse("Fri, 31 Dec 1999 23:59:59 GMT")).isEqualTo(Duration.ZERO);
    }

    @Test
    void shouldRewriteRequestThroughMiddlewareChainWhenIntercepted() {

        final ClientTransport terminal = request -> ClientResponse.of(STATUS_OK, request.headers().get(AUTHORIZATION));
        final ClientMiddleware auth
            = (request, chain) -> chain.send(request.toBuilder().header(AUTHORIZATION, BEARER).build());

        final ClientRequest incoming = ClientRequest.builder(ClientMethod.GET, SERVICE, "/").build();
        final ClientResponse response = auth.intercept(incoming, terminal);

        assertThat(response.body()).isEqualTo(BEARER);
    }
}
