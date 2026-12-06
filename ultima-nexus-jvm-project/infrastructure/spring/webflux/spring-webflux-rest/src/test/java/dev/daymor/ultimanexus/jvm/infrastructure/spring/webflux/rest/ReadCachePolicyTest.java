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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortCountFiltered;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllPaged;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortCountFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests for the HTTP cache policy a reactive read controller applies to its single-row, page and count replies.
 *
 * <p>
 * The policy is what {@code @Cached(httpCacheControl = ...)} compiles to on the reactive stack: the stack has no
 * service-tier cache, so the response header is the whole of it. The tests pin the three properties a shared cache
 * depends on: the directive and its scope, the validators ({@code ETag}, {@code Last-Modified}) surviving next to it
 * so a conditional request still revalidates, and a controller that declares no policy emitting no directive at all.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReadCachePolicyTest {

    /** A sample identity used across the assertions. */
    private static final Integer ID = 7;

    /** The version the validator tests report. */
    private static final long VERSION = 5L;

    /** The max-age every positive policy in these tests carries. */
    private static final long MAX_AGE = 600L;

    /** The instant the audited model reports. */
    private static final Instant MODIFIED = Instant.parse("2026-10-25T05:30:15Z");

    /** The body used by the header assertions. */
    private static final String BODY = "body";

    /** The directive of a shared policy with the max-age above. */
    private static final String PUBLIC_600 = "max-age=600, public";

    /** The directive of a private policy with the max-age above. */
    private static final String PRIVATE_600 = "max-age=600, private";

    /** The directive that forbids storing. */
    private static final String NO_STORE = "no-store";

    /** The entity tag of the version above. */
    private static final String ETAG = "\"5\"";

    /** The row count the count port answers. */
    private static final long TOTAL = 3L;

    /** The model every port answers. */
    private static final TestIdentifiable<Integer> MODEL = new TestIdentifiable<>(ID, "Acme");

    /** The identity function used as a pass-through mapper. */
    private static final Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> IDENTITY = model -> model;

    @Test
    void shouldEmitNoDirectiveWhenTheControllerDeclaresNoPolicy() {

        final ResponseEntity<String> response = ReadCachePolicy.none().ok(BODY, null, null);

        assertThat(response.getHeaders().getCacheControl()).isNull();
        assertThat(response.getHeaders().containsHeader(HttpHeaders.VARY)).isFalse();
    }

    @Test
    void shouldEmitPublicMaxAgeAndVaryAcceptWhenTheReplyMayBeShared() {

        final ResponseEntity<String> response = ReadCachePolicy.shared(MAX_AGE).ok(BODY, null, null);

        assertThat(response.getHeaders().getCacheControl()).isEqualTo(PUBLIC_600);
        assertThat(response.getHeaders().getVary()).containsExactly(HttpHeaders.ACCEPT);
    }

    @Test
    void shouldEmitPrivateMaxAgeWhenTheReplyIsForOneCallerOnly() {

        final ResponseEntity<String> response = ReadCachePolicy.privateTo(MAX_AGE).ok(BODY, null, null);

        assertThat(response.getHeaders().getCacheControl()).isEqualTo(PRIVATE_600);
        assertThat(response.getHeaders().getCacheControl()).doesNotContain("public");
    }

    @Test
    void shouldEmitNoStoreWhenCachingIsSuppressed() {

        final ResponseEntity<String> response = ReadCachePolicy.noStore().ok(BODY, VERSION, MODIFIED);

        assertThat(response.getHeaders().getCacheControl()).isEqualTo(NO_STORE);
        assertThat(response.getHeaders().getETag()).isEqualTo(ETAG);
    }

    @Test
    void shouldKeepValidatorsNextToDirectiveSoConditionalRequestStillRevalidates() {

        final ResponseEntity<String> response = ReadCachePolicy.privateTo(MAX_AGE).ok(BODY, VERSION, MODIFIED);

        assertThat(response.getHeaders().getETag()).isEqualTo(ETAG);
        assertThat(response.getHeaders().getLastModified()).isEqualTo(MODIFIED.toEpochMilli());
        assertThat(response.getHeaders().getCacheControl()).isEqualTo(PRIVATE_600);
    }

    @Test
    void shouldRejectNegativeMaxAge() {

        assertThatIllegalArgumentException().isThrownBy(() -> ReadCachePolicy.shared(-1L));
    }

    @Test
    void shouldApplyThePolicyToTheSingleRowReplyWhenTheControllerOverridesIt() {

        final ReactiveControllerFindById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>> controller
            = new ReactiveControllerFindById<>() {

                @Override
                public ReactiveInputPortFindById<Integer, TestIdentifiable<Integer>> getReactiveInputPortFindById() {

                    return () -> id -> flow(Mono.just(MODEL));
                }

                @Override
                public Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> findByIdResponseMapper() {

                    return IDENTITY;
                }

                @Override
                public ReadCachePolicy readCachePolicy() {

                    return ReadCachePolicy.privateTo(MAX_AGE);
                }

                @Override
                public Long versionOf(final TestIdentifiable<Integer> model) {

                    return VERSION;
                }
            };

        StepVerifier.create(controller.findById(ID)).assertNext(response -> {

            assertThat(response.getHeaders().getCacheControl()).isEqualTo(PRIVATE_600);
            assertThat(response.getHeaders().getETag()).isEqualTo(ETAG);
        }).verifyComplete();
    }

    @Test
    void shouldNotCacheTheSingleRowReplyWhenTheControllerDeclaresNoPolicy() {

        final ReactiveControllerFindById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>> controller
            = new ReactiveControllerFindById<>() {

                @Override
                public ReactiveInputPortFindById<Integer, TestIdentifiable<Integer>> getReactiveInputPortFindById() {

                    return () -> id -> flow(Mono.just(MODEL));
                }

                @Override
                public Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> findByIdResponseMapper() {

                    return IDENTITY;
                }
            };

        StepVerifier.create(controller.findById(ID))
            .assertNext(response -> assertThat(response.getHeaders().getCacheControl()).isNull())
            .verifyComplete();
    }

    @Test
    void shouldApplyThePolicyToThePageReply() {

        final ReactiveControllerFindAllPaged<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>> controller
            = new ReactiveControllerFindAllPaged<>() {

                @Override
                public
                    ReactiveInputPortFindAllPaged<Integer, TestIdentifiable<Integer>>
                    getReactiveInputPortFindAllPaged() {

                    return (filter, query) -> flow(
                        Mono.just((Page<TestIdentifiable<Integer>>) OffsetPage.of(List.of(MODEL), query.request())));
                }

                @Override
                public
                    ReactiveInputPortFindAllFiltered<Integer, TestIdentifiable<Integer>>
                    getReactiveInputPortFindAllFiltered() {

                    throw new UnsupportedOperationException();
                }

                @Override
                public Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> findAllResponseMapper() {

                    return IDENTITY;
                }

                @Override
                public ReadCachePolicy readCachePolicy() {

                    return ReadCachePolicy.shared(MAX_AGE);
                }
            };
        final FindAllQuery<TestIdentifiable<Integer>> query
            = FindAllQuery.of(PageRequest.ofPage(1L, 20, false), Order.unsorted());

        StepVerifier.create(controller.findAllPaged(query)).assertNext(response -> {

            assertThat(response.getHeaders().getCacheControl()).isEqualTo(PUBLIC_600);
            assertThat(response.getBody()).isNotNull();
        }).verifyComplete();
    }

    @Test
    void shouldApplyThePolicyToTheCountReply() {

        final ReactiveOutputPortCountFiltered<Integer> port = new ReactiveOutputPortCountFiltered<>() {

            @Override
            public Flow.Publisher<Long> count() {

                return flow(Mono.just(TOTAL));
            }

            @Override
            public Flow.Publisher<Long> count(final FilterRequest filter) {

                return flow(Mono.just(TOTAL));
            }
        };
        final ReactiveInputPortCountFiltered<Integer> input = () -> port;
        final ReactiveControllerCountFiltered<TypedFilterRequest, Integer> controller
            = new ReactiveControllerCountFiltered<>() {

                @Override
                public ReactiveInputPortCountFiltered<Integer> getReactiveInputPortCountFiltered() {

                    return input;
                }

                @Override
                public ReadCachePolicy readCachePolicy() {

                    return ReadCachePolicy.noStore();
                }
            };

        StepVerifier.create(controller.count(FilterRequest::empty))
            .assertNext(response -> assertThat(response.getHeaders().getCacheControl()).isEqualTo(NO_STORE))
            .verifyComplete();
    }

    private static <T> Flow.Publisher<T> flow(final Mono<T> mono) {

        return JdkFlowAdapter.publisherToFlowPublisher(mono);
    }
}
