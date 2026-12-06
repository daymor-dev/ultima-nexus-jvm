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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing.RoutingDataSource.RoutingKey;

import static org.assertj.core.api.Assertions.assertThat;

class RoutingDataSourceTest {

    /** The routing datasource whose lookup-key resolution is under test. */
    private final RoutingDataSource routingDataSource = new RoutingDataSource();

    @Test
    @SuppressWarnings("try")
    void shouldRouteToReplicaWhenReplicaPreferred() {

        try (ReplicaRoutingContext.Scope ignored = ReplicaRoutingContext.markReplica()) {

            assertThat(routingDataSource.determineCurrentLookupKey()).isEqualTo(RoutingKey.REPLICA);
        }
    }

    @Test
    void shouldRouteToPrimaryWhenNotPreferred() {

        assertThat(routingDataSource.determineCurrentLookupKey()).isEqualTo(RoutingKey.PRIMARY);
    }
}
