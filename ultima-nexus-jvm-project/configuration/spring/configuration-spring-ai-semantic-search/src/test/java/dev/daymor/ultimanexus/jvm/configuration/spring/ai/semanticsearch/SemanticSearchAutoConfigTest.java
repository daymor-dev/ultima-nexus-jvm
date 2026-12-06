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
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorSearchPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorSearchPort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Context tests of the semantic-search auto-configuration.
 *
 * @author Malcolm Rozé
 */
class SemanticSearchAutoConfigTest {

    /** The pgvector switch. */
    private static final String PGVECTOR = "ultima-nexus.ai.pgvector.enabled=true";

    /** The semantic-search switch. */
    private static final String SEMANTIC = "ultima-nexus.ai.semantic-search.enabled=true";

    /** The store dimension. */
    private static final String DIMENSION = "ultima-nexus.ai.pgvector.dimension=2";

    /** The store model. */
    private static final String MODEL = "ultima-nexus.ai.pgvector.embedding-model=model-a";

    /** The identifier of the stored document. */
    private static final String STORED = "a1";

    /** The route segment of the tests' collection. */
    private static final String NOTES = "notes";

    /** The word every fake row and query uses. */
    private static final String SAD = "sad";

    /** The auto-configuration under test. */
    private static final AutoConfigurations CONFIG = AutoConfigurations.of(SemanticSearchAutoConfig.class);

    private static SemanticCollection<String> collection(final String name) {

        return SemanticCollection.of(name, caller -> Mono.just(MetadataFilter.none()),
            (ids, caller) -> Mono.just(Map.of(STORED, "note")));
    }

    @SuppressWarnings("unchecked")
    private static SemanticSearchResult<String> searched(final ApplicationContext context) {

        final Principal caller = () -> "alice";
        return context.getBean(SemanticSearchService.class)
            .search((SemanticCollection<String>) context.getBean(NOTES), caller, SAD, null)
            .block();
    }

    private static ApplicationContextRunner runner() {

        return new ApplicationContextRunner().withConfiguration(CONFIG);
    }

    @Test
    void shouldRegisterNothingByDefault() {

        runner().withUserConfiguration(ReactiveStore.class)
            .run(context -> assertThat(context).doesNotHaveBean(SemanticSearchService.class));
    }

    @Test
    void shouldRegisterNothingWithoutThePgvectorStore() {

        runner().withUserConfiguration(ReactiveStore.class)
            .withPropertyValues(SEMANTIC)
            .run(context -> assertThat(context).doesNotHaveBean(SemanticSearchService.class));
    }

    @Test
    void shouldRegisterTheServiceOverReactiveStoreWhenEnabled() {

        runner().withUserConfiguration(ReactiveStore.class)
            .withPropertyValues(SEMANTIC, PGVECTOR, DIMENSION, MODEL)
            .run(context -> {

                assertThat(context).hasSingleBean(SemanticSearchService.class)
                    .hasSingleBean(QueryVectorCache.class)
                    .hasSingleBean(SemanticSearchHandler.class);
                assertThat(context).doesNotHaveBean(SemanticSearchMvcController.class)
                    .doesNotHaveBean(SemanticSearchFluxController.class);
            });
    }

    @Test
    void shouldServeOverTheBlockingStoreWhenOnlyTheJdbcPortsExist() {

        runner().withUserConfiguration(BlockingStore.class)
            .withPropertyValues(SEMANTIC, PGVECTOR, DIMENSION, MODEL)
            .run(context -> {

                final SemanticSearchResult<String> result = searched(context);

                assertThat(result).isNotNull();
                assertThat(result.mode()).isEqualTo(SemanticSearchResult.SEMANTIC);
                assertThat(result.results()).extracting(SemanticHit::id).containsExactly(STORED);
            });
    }

    @Test
    void shouldPublishTheMvcControllerOnServletApplication() {

        new WebApplicationContextRunner().withConfiguration(CONFIG)
            .withUserConfiguration(ReactiveStore.class)
            .withPropertyValues(SEMANTIC, PGVECTOR, DIMENSION, MODEL)
            .run(context -> assertThat(context).hasSingleBean(SemanticSearchMvcController.class)
                .doesNotHaveBean(SemanticSearchFluxController.class));
    }

    @Test
    void shouldPublishTheFluxControllerOnReactiveApplication() {

        new ReactiveWebApplicationContextRunner().withConfiguration(CONFIG)
            .withUserConfiguration(ReactiveStore.class)
            .withPropertyValues(SEMANTIC, PGVECTOR, DIMENSION, MODEL)
            .run(context -> assertThat(context).hasSingleBean(SemanticSearchFluxController.class)
                .doesNotHaveBean(SemanticSearchMvcController.class));
    }

    @Test
    void shouldRefuseToStartWhenTwoCollectionsShareName() {

        runner().withUserConfiguration(ReactiveStore.class, Clash.class)
            .withPropertyValues(SEMANTIC, PGVECTOR, DIMENSION, MODEL)
            .run(context -> assertThat(context).hasFailed()
                .getFailure()
                .hasRootCauseMessage("Two SemanticCollection beans are named 'notes'"));
    }

    @Test
    void shouldRefuseToStartWhenCollectionNameIsNotRouteSegment() {

        runner().withUserConfiguration(ReactiveStore.class, BadName.class)
            .withPropertyValues(SEMANTIC, PGVECTOR, DIMENSION, MODEL)
            .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void shouldEmbedThroughTheGovernedBlockingPortWhenTheQuotaCapabilityIsOn() {

        final FakeVectors governed = new FakeVectors().word(SAD, 1.0F, 0.0F).store(STORED, SAD, Map.of());
        final FakeVectors bare = new FakeVectors().word(SAD, 1.0F, 0.0F);
        final AtomicInteger governedCalls = new AtomicInteger();
        final EmbeddingPort blocking = new EmbeddingPort() {

            @Override
            public float[] embed(final String text) {

                return new float[] {
                    1.0F, 0.0F
                };
            }

            @Override
            public AiResponse<List<float[]>> embedAll(final String model, final List<String> texts) {

                governedCalls.incrementAndGet();
                return AiResponse.unmetered(texts.stream().map(this::embed).toList());
            }
        };

        // Each lambda or wrapper implements exactly one port, so the context sees one bean per type.
        final ReactiveEmbeddingPort reactiveEmbeddings = bare::embedAll;
        final ReactiveVectorSearchPort search = governed::searchByVector;
        final ReactiveVectorCatalogPort catalog = new DelegatingCatalog(governed);

        runner().withBean(EmbeddingPort.class, () -> blocking)
            .withBean(ReactiveEmbeddingPort.class, () -> reactiveEmbeddings)
            .withBean(ReactiveVectorSearchPort.class, () -> search)
            .withBean(ReactiveVectorCatalogPort.class, () -> catalog)
            .withBean(NOTES, SemanticCollection.class, () -> collection(NOTES))
            .withPropertyValues(SEMANTIC, PGVECTOR, DIMENSION, MODEL, "ultima-nexus.ai.quota.enabled=true")
            .run(context -> {

                assertThat(context).hasNotFailed();
                searched(context);

                assertThat(governedCalls).hasValue(1);
                assertThat(bare.embeddings()).isZero();
            });
    }

    /** A reactive store, model and one collection. */
    @Configuration(proxyBeanMethods = false)
    static class ReactiveStore {

        /** The fake model and store. */
        private final FakeVectors fake = new FakeVectors().word(SAD, 1.0F, 0.0F).store(STORED, SAD, Map.of());

        @Bean
        FakeVectors vectors() {

            return fake;
        }

        @Bean
        SemanticCollection<String> notes() {

            return collection(NOTES);
        }
    }

    /** A blocking store and one collection; the embedding port is the reactive fake. */
    @Configuration(proxyBeanMethods = false)
    static class BlockingStore {

        /** The fake model and store. */
        private final FakeVectors fake = new FakeVectors().word(SAD, 1.0F, 0.0F).store(STORED, SAD, Map.of());

        @Bean
        ReactiveEmbeddingPort embeddings() {

            return fake;
        }

        @Bean
        VectorSearchPort search() {

            return (vector, topK, threshold, filter) -> List.of(new VectorDocument(STORED, SAD, Map.of("score", 1.0)));
        }

        @Bean
        VectorCatalogPort catalog() {

            return new OneStoredCatalog(STORED);
        }

        @Bean
        SemanticCollection<String> notes() {

            return collection(NOTES);
        }
    }

    /** Two collections of one name. */
    @Configuration(proxyBeanMethods = false)
    static class Clash {

        @Bean
        SemanticCollection<String> first() {

            return collection(NOTES);
        }

        @Bean
        SemanticCollection<String> second() {

            return collection(NOTES);
        }
    }

    /** A collection with a name that is not a route segment. */
    @Configuration(proxyBeanMethods = false)
    static class BadName {

        @Bean
        SemanticCollection<String> bad() {

            return collection("../admin");
        }
    }
}
