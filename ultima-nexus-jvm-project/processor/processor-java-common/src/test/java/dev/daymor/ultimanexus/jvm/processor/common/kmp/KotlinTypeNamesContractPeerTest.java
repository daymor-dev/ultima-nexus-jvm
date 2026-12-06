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

package dev.daymor.ultimanexus.jvm.processor.common.kmp;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that a history read is spelled as the multiplatform runtime's peer of the server's revision view.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KotlinTypeNamesContractPeerTest {

    @Test
    void shouldRenderTheMultiplatformPeerOfTheHistoryRevision() {

        final TypeName type
            = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.history", "HistoryRevisionView");

        assertThat(KotlinTypeNames.renderNullable(type))
            .as("a history read decodes into the runtime's peer, which exists on every target")
            .isEqualTo("dev.daymor.ultimanexus.kmp.client.KmpHistoryRevision?");
    }

    @Test
    void shouldRenderTheMultiplatformPeersOfTheWebhookAndDataSubjectContracts() {

        final String webhook = "dev.daymor.ultimanexus.jvm.application.contract.webhook";
        final String privacy = "dev.daymor.ultimanexus.jvm.application.contract.privacy";

        assertThat(KotlinTypeNames.render(ClassName.get(webhook, "SubscriptionRequest")))
            .isEqualTo("dev.daymor.ultimanexus.kmp.client.KmpSubscriptionRequest");
        assertThat(KotlinTypeNames.render(ClassName.get(webhook, "WebhookRegistration")))
            .isEqualTo("dev.daymor.ultimanexus.kmp.client.KmpWebhookRegistration");
        assertThat(KotlinTypeNames.render(ClassName.get(webhook, "WebhookSecret")))
            .isEqualTo("dev.daymor.ultimanexus.kmp.client.KmpWebhookSecret");
        assertThat(KotlinTypeNames.render(ClassName.get(webhook, "WebhookSubscription")))
            .isEqualTo("dev.daymor.ultimanexus.kmp.client.KmpWebhookSubscription");
        assertThat(KotlinTypeNames.render(ClassName.get(webhook, "WebhookDelivery")))
            .isEqualTo("dev.daymor.ultimanexus.kmp.client.KmpWebhookDelivery");
        assertThat(KotlinTypeNames.render(ClassName.get(privacy, "SubjectExport")))
            .isEqualTo("dev.daymor.ultimanexus.kmp.client.KmpSubjectExport");
        assertThat(KotlinTypeNames.render(ClassName.get(privacy, "ErasureRequest")))
            .isEqualTo("dev.daymor.ultimanexus.kmp.client.KmpErasureRequest");
        assertThat(KotlinTypeNames.render(ClassName.get(privacy, "ErasureReport")))
            .isEqualTo("dev.daymor.ultimanexus.kmp.client.KmpErasureReport");
    }
}
