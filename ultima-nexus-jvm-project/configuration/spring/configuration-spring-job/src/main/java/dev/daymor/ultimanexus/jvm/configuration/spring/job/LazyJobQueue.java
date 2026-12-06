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

package dev.daymor.ultimanexus.jvm.configuration.spring.job;

import java.util.Collection;
import java.util.concurrent.Flow;

import org.springframework.beans.factory.ObjectProvider;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;

/**
 * Resolves the job queue on first use instead of when the engine is created.
 *
 * <p>
 * The queue reads the definition of every job handler while it is created. A handler whose engine itself enqueues
 * (the AI enrichment, the embedding indexer) would need the queue that needs the handler: injecting the queue directly
 * is a cycle. Resolving it per call breaks the cycle without changing what the engine does with it.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveJobQueuePort queue = new LazyJobQueue(beanFactory.getBeanProvider(ReactiveJobQueuePort.class));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class LazyJobQueue implements ReactiveJobQueuePort {

    /** Where the queue is looked up. */
    private final ObjectProvider<ReactiveJobQueuePort> provider;

    /**
     * Creates the delegate.
     *
     * @param queue the provider of the application's job queue.
     */
    public LazyJobQueue(final ObjectProvider<ReactiveJobQueuePort> queue) {

        this.provider = queue;
    }

    @Override
    public Flow.Publisher<Job> enqueue(final JobRequest request) {

        return provider.getObject().enqueue(request);
    }

    @Override
    public Flow.Publisher<Job> jobs(final String kind, final String key) {

        return provider.getObject().jobs(kind, key);
    }

    @Override
    public Flow.Publisher<Job> latest(final String kind, final Collection<String> keys) {

        return provider.getObject().latest(kind, keys);
    }

    @Override
    public Flow.Publisher<Job> find(final String id) {

        return provider.getObject().find(id);
    }

    @Override
    public Flow.Publisher<Job> retry(final String id) {

        return provider.getObject().retry(id);
    }

    @Override
    public Flow.Publisher<Job> cancel(final String id) {

        return provider.getObject().cancel(id);
    }
}
