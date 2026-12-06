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

package dev.daymor.ultimanexus.jvm.application.contract.discovery;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Client-side load-balancing strategy choosing which of a service's
 * instances receives the next call.
 *
 * <p>
 * Separated from {@link ServiceResolverPort} because the two answer
 * different questions: the resolver knows <em>which instances exist</em>
 * (a registry concern), while the selector decides <em>which one to
 * use</em> (a traffic-shaping concern). Keeping them apart means a
 * round-robin, random, or sticky strategy applies unchanged across every
 * discovery backend, and an application can replace the strategy without
 * touching discovery.
 * </p>
 *
 * <p>
 * Implementations are called on every outbound request and must be safe for
 * concurrent use.
 * </p>
 *
 * {@snippet :
 * InstanceSelector selector = ...;
 *
 * ServiceInstance chosen = selector.select(resolver.instances("billing"));
 * }
 *
 * @author Malcolm Rozé
 * @see    ServiceResolverPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface InstanceSelector {

    /**
     * Chooses the instance to call from the candidates.
     *
     * @param  instances the candidate instances, never {@code null};
     *                   possibly empty.
     * @return           the chosen instance, or {@code null} when there was
     *                   no candidate to choose from.
     */
    @Nullable
    ServiceInstance select(List<ServiceInstance> instances);
}
