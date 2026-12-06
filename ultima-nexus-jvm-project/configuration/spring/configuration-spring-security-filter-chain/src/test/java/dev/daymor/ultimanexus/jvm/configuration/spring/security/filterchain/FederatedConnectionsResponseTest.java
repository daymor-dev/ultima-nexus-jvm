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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.security.ConnectedIdentity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FederatedConnectionsResponse}: the provider list, the
 * attached identities with their optional members left out, and escaping.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedConnectionsResponseTest {

    @Test
    void shouldListProvidersInOrder() {

        assertThat(FederatedConnectionsResponse
            .providers(List.of(FederatedLoginFixtures.GOOGLE, FederatedLoginFixtures.GITHUB)))
            .isEqualTo("{\"providers\":[\"google\",\"github\"]}");
    }

    @Test
    void shouldWriteEmptyProviderList() {

        assertThat(FederatedConnectionsResponse.providers(List.of())).isEqualTo("{\"providers\":[]}");
    }

    @Test
    void shouldLeaveOutAddressAndDateNobodyKept() {

        assertThat(FederatedConnectionsResponse
            .connected(List.of(FederatedConnectorProbe.GITHUB_IDENTITY, FederatedConnectorProbe.GOOGLE_IDENTITY)))
            .isEqualTo(FederatedConnectorProbe.CONNECTED_JSON);
    }

    @Test
    void shouldWriteEmptyConnectedList() {

        assertThat(FederatedConnectionsResponse.connected(List.of())).isEqualTo("{\"connected\":[]}");
    }

    @Test
    void shouldEscapeQuotesInSubject() {

        final ConnectedIdentity quoted = new ConnectedIdentity(FederatedLoginFixtures.GITHUB, "a\"b", null, null);

        assertThat(FederatedConnectionsResponse.connected(List.of(quoted))).contains("\"subject\":\"a\\\"b\"");
    }
}
