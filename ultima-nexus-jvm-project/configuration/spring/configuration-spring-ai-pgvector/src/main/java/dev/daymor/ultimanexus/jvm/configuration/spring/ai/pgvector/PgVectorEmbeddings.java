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
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.core.env.Environment;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;

/**
 * Chooses the embedding port a pgvector store embeds through, when the first
 * document is embedded.
 *
 * <p>
 * An explicit {@code ultima-nexus.ai.pgvector.embedding-bean} always wins.
 * Otherwise the blocking store uses the context's {@link EmbeddingPort}, which
 * the quota capability wraps when it is on. The reactive store uses the
 * {@link ReactiveEmbeddingPort} of the context, except that with
 * {@code ultima-nexus.ai.quota.enabled=true} it prefers the blocking
 * {@link EmbeddingPort}, the one the quota governor wraps, run on a worker
 * thread; so an application that declares its own reactive port still has
 * its store embeddings governed.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveEmbeddingPort port = PgVectorEmbeddings.reactive(beanFactory, environment, null);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PgVectorEmbeddings {

    /** The property switching the quota capability on. */
    static final String QUOTA_ENABLED = "ultima-nexus.ai.quota.enabled";

    private PgVectorEmbeddings() {

        // Not instantiable
    }

    /**
     * The blocking embedding port, resolved on first use.
     *
     * @param  beans    the bean factory.
     * @param  beanName the explicitly named bean, or {@code null}.
     * @return          the port.
     */
    public static EmbeddingPort blocking(final BeanFactory beans, final @Nullable String beanName) {

        return new LazyEmbeddingPort(() -> resolveBlocking(beans, beanName));
    }

    /**
     * The reactive embedding port, resolved on first use: the one the pgvector store embeds through, so a caller
     * that embeds on its own is governed exactly like the store.
     *
     * @param  beans       the bean factory.
     * @param  environment tells whether the quota capability is on.
     * @param  beanName    the explicitly named bean, or {@code null}.
     * @return             the port.
     */
    public static ReactiveEmbeddingPort reactive(
        final BeanFactory beans, final Environment environment, final @Nullable String beanName) {

        return (model, texts) -> resolveReactive(beans, environment, beanName).embedAll(model, texts);
    }

    private static EmbeddingPort resolveBlocking(final BeanFactory beans, final @Nullable String beanName) {

        if (beanName != null) {

            return beans.getBean(beanName, EmbeddingPort.class);
        }
        return beans.getBean(EmbeddingPort.class);
    }

    private static ReactiveEmbeddingPort resolveReactive(
        final BeanFactory beans, final Environment environment, final @Nullable String beanName) {

        if (beanName != null) {

            return named(beans.getBean(beanName), beanName);
        }

        final EmbeddingPort blocking = beans.getBeanProvider(EmbeddingPort.class).getIfAvailable();
        final ReactiveEmbeddingPort reactive = beans.getBeanProvider(ReactiveEmbeddingPort.class).getIfAvailable();
        final boolean governed = environment.getProperty(QUOTA_ENABLED, Boolean.class, Boolean.FALSE);

        if (blocking != null && (governed || reactive == null)) {

            return new ReactiveEmbeddingBridge(blocking);
        }

        if (reactive == null) {

            throw new IllegalStateException("The reactive pgvector store needs a ReactiveEmbeddingPort or an "
                + "EmbeddingPort bean; add an embedding provider such as starter-spring-ai");
        }
        return reactive;
    }

    private static ReactiveEmbeddingPort named(final Object bean, final String beanName) {

        if (bean instanceof ReactiveEmbeddingPort reactive) {

            return reactive;
        }

        if (bean instanceof EmbeddingPort blocking) {

            return new ReactiveEmbeddingBridge(blocking);
        }
        throw new IllegalStateException("ultima-nexus.ai.pgvector.embedding-bean '"
            + beanName
            + "' is neither an EmbeddingPort nor a ReactiveEmbeddingPort");
    }

    /**
     * A reactive view of a blocking port that runs each call on a worker
     * thread, so the event loop is never held.
     *
     * @param port the blocking port.
     */
    private record ReactiveEmbeddingBridge(EmbeddingPort port) implements ReactiveEmbeddingPort {

        @Override
        public
            Flow.Publisher<AiResponse<List<float[]>>> embedAll(final @Nullable String model, final List<String> texts) {

            return ReactorBridge.call(() -> port.embedAll(model, texts));
        }
    }
}
