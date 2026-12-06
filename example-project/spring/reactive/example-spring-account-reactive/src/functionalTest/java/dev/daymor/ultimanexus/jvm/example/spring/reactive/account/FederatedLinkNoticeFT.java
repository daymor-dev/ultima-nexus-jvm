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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.account;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.test.functional.spring.account.AccountJourneyContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A federated sign-in whose provider vouches for the address of an existing account links to it, and the holder of the
 * address is told, through the application's real mail transport, without the notice naming the provider.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedLinkNoticeFT extends AccountFixture implements AccountJourneyContext {

    /** The provider of the test. */
    private static final String PROVIDER = "linkprovider";

    /** How long the test waits for the sign-in. */
    private static final Duration WAIT = Duration.ofSeconds(30);

    /** The module's linker. */
    @Autowired
    private ReactiveFederatedAccountLinker linker;

    @Override
    public Duration stepUpWindow() {

        return STEP_UP_WINDOW;
    }

    @Test
    void shouldMailTheHolderOfTheAddressWhenVerifiedProviderIsLinkedToItsAccount() {

        final String name = uniqueName();
        final String subject = "subject-" + name;
        activate(name);
        final FederatedIdentity identity
            = new FederatedIdentity(PROVIDER, subject, addressOf(name), true, name, Map.of());

        final LinkedAccount linked = ReactorFlow.toMono(linker.link(identity)).block(WAIT);

        assertThat(linked).isNotNull();
        final Notification notice = mails().await(addressOf(name), subjects().linked());
        assertThat(notice.textBody()).doesNotContain(PROVIDER).doesNotContain(subject);
    }
}
