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

package dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow;

import java.util.concurrent.Flow;

import org.reactivestreams.Publisher;
import reactor.adapter.JdkFlowAdapter;

/**
 * A {@link Flow.Publisher} that remembers the Reactor source it exposes.
 *
 * <p>
 * Remembering it is the whole point: {@link ReactorFlow#toFlux(Flow.Publisher)}
 * hands the source back instead of subscribing through a {@code Flow.Subscriber},
 * which is the hop that loses the subscriber context. A subscriber that is not
 * Reactor's is served through {@link JdkFlowAdapter}, as it always was.
 * </p>
 *
 * @param <T>    the element type.
 * @param source the Reactor publisher being exposed.
 */
record ReactorBackedFlowPublisher<T>(Publisher<T> source) implements Flow.Publisher<T> {

    @Override
    public void subscribe(final Flow.Subscriber<? super T> subscriber) {

        JdkFlowAdapter.publisherToFlowPublisher(source).subscribe(subscriber);
    }
}
