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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.pgvector;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests of the embedding port selection of the pgvector stores.
 *
 * @author Malcolm Rozé
 */
class PgVectorEmbeddingsTest {

    /** The marker the blocking stub returns. */
    private static final float BLOCKING = 1.0F;

    /** The marker the reactive stub returns. */
    private static final float REACTIVE = 2.0F;

    /** The bean name of the reactive port. */
    private static final String REACTIVE_BEAN = "ownReactive";

    /** The bean name of the blocking port. */
    private static final String BLOCKING_BEAN = "governedEmbedding";

    /** The blocking stub. */
    private static final EmbeddingPort BLOCKING_PORT = text -> new float[] {
        BLOCKING
    };

    /** The reactive stub. */
    private static final ReactiveEmbeddingPort REACTIVE_PORT
        = (model, texts) -> ReactorFlow.toFlow(Mono.just(AiResponse.unmetered(List.of(new float[] {
            REACTIVE
        }))));

    private static StandardEnvironment environment(final boolean quota) {

        final StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources()
            .addFirst(new MapPropertySource("test", Map.of(PgVectorEmbeddings.QUOTA_ENABLED, quota)));
        return environment;
    }

    private static DefaultListableBeanFactory beans() {

        final DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        beans.registerSingleton(BLOCKING_BEAN, BLOCKING_PORT);
        beans.registerSingleton(REACTIVE_BEAN, REACTIVE_PORT);
        return beans;
    }

    private static float marker(final ReactiveEmbeddingPort port) {

        return ReactorFlow.toMono(port.embedAll("m", List.of("t"))).block().value().getFirst()[0];
    }

    @Test
    void shouldEmbedThroughTheBlockingPortWhenQuotaIsOn() {

        assertThat(marker(PgVectorEmbeddings.reactive(beans(), environment(true), null))).isEqualTo(BLOCKING);
    }

    @Test
    void shouldEmbedThroughTheReactivePortWhenQuotaIsOff() {

        assertThat(marker(PgVectorEmbeddings.reactive(beans(), environment(false), null))).isEqualTo(REACTIVE);
    }

    @Test
    void shouldEmbedThroughTheNamedBeanWhenEmbeddingBeanIsSet() {

        assertThat(marker(PgVectorEmbeddings.reactive(beans(), environment(false), BLOCKING_BEAN))).isEqualTo(BLOCKING);
        assertThat(marker(PgVectorEmbeddings.reactive(beans(), environment(true), REACTIVE_BEAN))).isEqualTo(REACTIVE);
        assertThat(PgVectorEmbeddings.blocking(beans(), BLOCKING_BEAN).embed("t")).containsExactly(BLOCKING);
    }

    @Test
    void shouldFallBackToTheBlockingPortWhenNoReactivePortExists() {

        final DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        beans.registerSingleton(BLOCKING_BEAN, BLOCKING_PORT);

        assertThat(marker(PgVectorEmbeddings.reactive(beans, environment(false), null))).isEqualTo(BLOCKING);
    }

    @Test
    void shouldFailWithActionableMessageWhenNoEmbeddingPortExists() {

        final ReactiveEmbeddingPort port
            = PgVectorEmbeddings.reactive(new DefaultListableBeanFactory(), environment(false), null);

        assertThatThrownBy(() -> port.embedAll("m", List.of("t"))).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("EmbeddingPort");
    }

    @Test
    void shouldRejectNamedBeanWhenItIsNotAnEmbeddingPort() {

        final DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        beans.registerSingleton("odd", "not a port");
        final ReactiveEmbeddingPort port = PgVectorEmbeddings.reactive(beans, environment(false), "odd");

        assertThatThrownBy(() -> port.embedAll("m", List.of("t"))).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("odd");
    }
}
