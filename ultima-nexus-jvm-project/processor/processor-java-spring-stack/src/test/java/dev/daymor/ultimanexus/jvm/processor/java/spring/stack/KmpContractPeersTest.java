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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalDataConfig;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the multiplatform client decodes history, webhook and data-subject calls into the runtime's own types,
 * so the client compiles on every target.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpContractPeersTest {

    /** The package no multiplatform client may reach into. */
    private static final String JVM_PACKAGE = "dev.daymor.ultimanexus.jvm";

    /** Why the generated client must not name the JVM package. */
    private static final String NO_JVM_IMPORT = "a multiplatform client imports nothing from the JVM-only modules";

    /** The runtime peer a secret rotation decodes into. */
    private static final String WEBHOOK_SECRET = "dev.daymor.ultimanexus.kmp.client.KmpWebhookSecret";

    /** The package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** The simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Company";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    @Test
    void shouldDecodeWebhookCallsIntoTheRuntimePeersWithoutAnyJvmImport() {

        final ClientCapabilities capabilities = new ClientCapabilities(StoreFileConfigs.none(), ExportConfig.disabled(),
            HistoryConfig.disabled(), PersonalDataConfig.disabled(),
            new WebhookSubscribableConfig(true, List.of("Company.CREATED"), "", true), false);

        final String source = generate(capabilities);

        assertThat(source).as("webhook calls")
            .contains("body: dev.daymor.ultimanexus.kmp.client.KmpSubscriptionRequest")
            .contains("): dev.daymor.ultimanexus.kmp.client.KmpWebhookRegistration?")
            .contains("suspend fun rotateWebhookSecret(")
            .contains("): " + WEBHOOK_SECRET + "? {")
            .contains("sendForObject<" + WEBHOOK_SECRET + ">(request)")
            .contains("List<dev.daymor.ultimanexus.kmp.client.KmpWebhookSubscription>")
            .contains("List<dev.daymor.ultimanexus.kmp.client.KmpWebhookDelivery>")
            .as(NO_JVM_IMPORT)
            .doesNotContain(JVM_PACKAGE);
    }

    @Test
    void shouldDecodeDataSubjectCallsIntoTheRuntimePeersWithoutAnyJvmImport() {

        final ClientCapabilities capabilities
            = new ClientCapabilities(StoreFileConfigs.none(), ExportConfig.disabled(), HistoryConfig.disabled(),
                new PersonalDataConfig(true, List.of()), WebhookSubscribableConfig.disabled(), false);

        final String source = generate(capabilities);

        assertThat(source).as("data-subject calls")
            .contains("dev.daymor.ultimanexus.kmp.client.KmpSubjectExport")
            .contains("dev.daymor.ultimanexus.kmp.client.KmpErasureRequest")
            .contains("dev.daymor.ultimanexus.kmp.client.KmpErasureReport")
            .as(NO_JVM_IMPORT)
            .doesNotContain(JVM_PACKAGE);
    }

    @Test
    void shouldDecodeHistoryReadsIntoTheRuntimePeerWithoutAnyJvmImport() {

        final HistoryConfig history = new HistoryConfig(true, HistoryStrategy.SNAPSHOT, true, List.of());
        final ClientCapabilities capabilities = new ClientCapabilities(StoreFileConfigs.none(), ExportConfig.disabled(),
            history, PersonalDataConfig.disabled(), WebhookSubscribableConfig.disabled(), false);

        assertThat(generate(capabilities)).as("history reads")
            .contains("List<dev.daymor.ultimanexus.kmp.client.KmpHistoryRevision>")
            .doesNotContain(JVM_PACKAGE);
    }

    private static String generate(final ClientCapabilities capabilities) {

        return new KmpClientGenerator(metadata(), "companies", "", QueryConfig.disabled(), ProjectionConfig.disabled(),
            capabilities).generate();
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "CompanyEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/companies")
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }
}
