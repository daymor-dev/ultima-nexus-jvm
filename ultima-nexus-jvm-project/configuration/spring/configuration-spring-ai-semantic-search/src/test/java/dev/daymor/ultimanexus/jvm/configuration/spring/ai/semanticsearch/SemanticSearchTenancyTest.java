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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import java.security.Principal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import reactor.util.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the semantic search over tenants' documents: a caller sees only the documents of the tenant the
 * request is bound to, never another tenant's hits, count or scores, and a tenant-scoped collection is never searched
 * without a tenant.
 *
 * @author Malcolm Rozé
 */
class SemanticSearchTenancyTest {

    /** The tenant whose notes are embedded. */
    private static final String ACME = "acme";

    /** The tenant that searches. */
    private static final String GLOBEX = "globex";

    /** The word stored and asked. */
    private static final String SAD = "sad";

    /** The route segment of the collection. */
    private static final String NOTES = "notes";

    /** The id of acme's note. */
    private static final String ACME_NOTE = "x1";

    /** The id of the shared note. */
    private static final String SHARED_NOTE = "s1";

    /** The longest query accepted. */
    private static final int MAX_QUERY = 20;

    /** The model and store. */
    private final FakeVectors vectors = new FakeVectors().word(SAD, 1.0F, 0.0F)
        .storeFor(ACME, ACME_NOTE, SAD, Map.of())
        .store(SHARED_NOTE, SAD, Map.of());

    /** The tenant bound to the calling thread, as a servlet request binds it. */
    private final AtomicReference<@Nullable String> thread = new AtomicReference<>();

    /** The service under test. */
    private final SemanticSearchService service
        = new SemanticSearchService(vectors, vectors, vectors, new QueryVectorCache(10, Duration.ofHours(1)),
            new SemanticSearchSettings("model-a", MAX_QUERY, 5, 5, 0.0), new BoundTenant(new ThreadTenant(thread)));

    private static SemanticCollection<String> collection(final boolean tenantScoped, final MetadataFilter scope) {

        return new SemanticCollection<>() {

            @Override
            public String name() {

                return NOTES;
            }

            @Override
            public boolean tenantScoped() {

                return tenantScoped;
            }

            @Override
            public Mono<MetadataFilter> scope(final @Nullable Principal caller) {

                return Mono.just(scope);
            }

            @Override
            public Mono<Map<String, String>> visible(final List<String> ids, final @Nullable Principal caller) {

                return Mono.just(Map.of(ACME_NOTE, "acme's note", SHARED_NOTE, "everyone's note"));
            }
        };
    }

    private static SemanticCollection<String> tenantNotes() {

        return collection(true, MetadataFilter.none());
    }

    private static Principal alice() {

        return () -> "alice";
    }

    private static Context boundTo(final Context context, final String tenant) {

        return context.put(TenantPropagation.CONTEXT_KEY, tenant);
    }

    private Mono<SemanticSearchResult<String>> searchIn(final SemanticCollection<String> notes, final String tenant) {

        return service.search(notes, alice(), SAD, null).contextWrite(context -> boundTo(context, tenant));
    }

    @Test
    void shouldNeverSeeAnotherTenantsHitsCountOrScoresWhenSearchingUnderOneTenant() {

        StepVerifier.create(searchIn(tenantNotes(), GLOBEX)).assertNext(result -> {

            assertThat(result.results()).isEmpty();
            assertThat(result.reason()).isEqualTo(SemanticSearchResult.NOTHING_EMBEDDED);
        }).verifyComplete();
    }

    @Test
    void shouldRankTheBoundTenantsDocumentsWhenTheCollectionIsTenantScoped() {

        StepVerifier.create(searchIn(tenantNotes(), ACME))
            .assertNext(result -> assertThat(result.results()).extracting(SemanticHit::id).containsExactly(ACME_NOTE))
            .verifyComplete();
    }

    @Test
    void shouldSearchTheBoundTenantWhateverTenantTheScopeNames() {

        final SemanticCollection<String> naming = collection(true, MetadataFilter.none().withTenant(ACME));

        StepVerifier.create(searchIn(naming, GLOBEX))
            .assertNext(result -> assertThat(result.results()).isEmpty())
            .verifyComplete();
    }

    @Test
    void shouldRankTheSharedDocumentsOnlyWhenTheCollectionIsNotTenantScoped() {

        final SemanticCollection<String> shared = collection(false, MetadataFilter.none().withTenant(ACME));

        StepVerifier.create(searchIn(shared, ACME))
            .assertNext(result -> assertThat(result.results()).extracting(SemanticHit::id).containsExactly(SHARED_NOTE))
            .verifyComplete();
    }

    @Test
    void shouldRefuseTenantScopedSearchBeforeEmbeddingWhenNoTenantIsBound() {

        StepVerifier.create(service.search(tenantNotes(), alice(), SAD, null))
            .expectError(TenantRequiredException.class)
            .verify();

        assertThat(vectors.embeddings()).isZero();
    }

    @Test
    void shouldReadTheThreadsTenantWhenThePipelineCarriesNone() {

        thread.set(ACME);

        StepVerifier.create(service.search(tenantNotes(), alice(), SAD, null))
            .assertNext(result -> assertThat(result.results()).extracting(SemanticHit::id).containsExactly(ACME_NOTE))
            .verifyComplete();
    }

    @Test
    void shouldEmbedTheSameQueryOncePerTenantWhenTenantsAskIt() {

        StepVerifier.create(searchIn(tenantNotes(), ACME)).expectNextCount(1).verifyComplete();
        StepVerifier.create(searchIn(tenantNotes(), ACME)).expectNextCount(1).verifyComplete();
        StepVerifier.create(searchIn(tenantNotes(), GLOBEX)).expectNextCount(1).verifyComplete();

        assertThat(vectors.embeddings()).isEqualTo(2);
    }

    @Test
    void shouldAnswerTenantRequiredWhenTheEndpointIsCalledWithNoTenant() {

        final SemanticSearchHandler handler
            = new SemanticSearchHandler(Map.of(NOTES, tenantNotes()), service, MAX_QUERY, true);

        StepVerifier.create(handler.handle(NOTES, SAD, null, alice())).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody()).isInstanceOfSatisfying(ProblemDetail.class,
                problem -> assertThat(problem.getProperties()).containsEntry(SemanticSearchHandler.CODE,
                    TenantRequiredException.TENANT_REQUIRED_CODE));
        }).verifyComplete();
    }

    /**
     * A thread-bound tenant read from a reference.
     *
     * @param bound the tenant, empty for none.
     */
    private record ThreadTenant(AtomicReference<@Nullable String> bound) implements TenantContext {

        @Override
        public void set(final Object tenant) {

            bound.set(tenant.toString());
        }

        @Override
        public Optional<Object> getCurrentTenant() {

            return Optional.ofNullable(bound.get());
        }

        @Override
        public void clear() {

            bound.set(null);
        }
    }
}
