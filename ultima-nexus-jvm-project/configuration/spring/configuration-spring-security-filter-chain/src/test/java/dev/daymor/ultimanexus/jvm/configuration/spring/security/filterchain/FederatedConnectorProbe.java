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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.security.ConnectedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;

/**
 * A blocking connector for the broker tests: the fixture account has two
 * identities attached, every removal answers the outcome the test chose, and
 * each removal asked for is recorded.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FederatedConnectorProbe implements FederatedConnector {

    /** When the GitHub identity was attached. */
    static final Instant CONNECTED_AT = Instant.parse("2026-09-01T08:30:00Z");

    /** The GitHub identity, with everything an application may keep. */
    static final ConnectedIdentity GITHUB_IDENTITY = new ConnectedIdentity(FederatedLoginFixtures.GITHUB,
        String.valueOf(FederatedLoginFixtures.GITHUB_ID), "alice@example.com", CONNECTED_AT);

    /** The Google identity, with neither address nor date kept. */
    static final ConnectedIdentity GOOGLE_IDENTITY
        = new ConnectedIdentity(FederatedLoginFixtures.GOOGLE, FederatedLoginFixtures.GOOGLE_SUBJECT, null, null);

    /** The document listing both identities. */
    static final String CONNECTED_JSON = "{\"connected\":["
        + "{\"provider\":\"github\",\"subject\":\"583231\",\"email\":\"alice@example.com\","
        + "\"connectedAt\":\"2026-09-01T08:30:00Z\"},"
        + "{\"provider\":\"google\",\"subject\":\"104397823409128374\"}]}";

    /** What every removal answers. */
    private final FederatedDisconnectOutcome outcome;

    /** Every removal asked for, as {@code account/provider}. */
    private final List<String> recordedDisconnects = new ArrayList<>();

    /**
     * Creates the probe.
     *
     * @param disconnectOutcome What every removal answers.
     */
    FederatedConnectorProbe(final FederatedDisconnectOutcome disconnectOutcome) {

        this.outcome = disconnectOutcome;
    }

    @Override
    public FederatedConnectOutcome connect(final String accountId, final FederatedIdentity identity) {

        return FederatedConnectOutcome.CONNECTED;
    }

    @Override
    public List<ConnectedIdentity> connected(final String accountId) {

        if (FederatedLoginFixtures.ACCOUNT_ID.equals(accountId)) {

            return List.of(GITHUB_IDENTITY, GOOGLE_IDENTITY);
        }

        return List.of();
    }

    @Override
    public FederatedDisconnectOutcome disconnect(final String accountId, final String provider) {

        recordedDisconnects.add(accountId + "/" + provider);

        return outcome;
    }

    /**
     * Every removal asked for.
     *
     * @return The removals, as {@code account/provider}, oldest first.
     */
    List<String> disconnects() {

        return List.copyOf(recordedDisconnects);
    }
}
