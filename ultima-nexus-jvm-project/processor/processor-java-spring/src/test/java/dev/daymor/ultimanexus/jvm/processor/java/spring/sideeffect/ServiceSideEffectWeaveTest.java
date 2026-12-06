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

package dev.daymor.ultimanexus.jvm.processor.java.spring.sideeffect;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AiCapability;
import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.NotificationChannel;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AiDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.NotificationDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ServiceSideEffectWeave} and
 * {@link StoreKeepingSideEffects} — store-keeping side-effect resolution and
 * the generated write overrides that run the side-effect around the persisted
 * result.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ServiceSideEffectWeaveTest {

    /** Test entity package. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test entity simple name. */
    private static final String ENTITY_NAME = "Summary";

    /** Test entity model simple name. */
    private static final String ENTITY_SIMPLE = "SummaryEntity";

    /** The enrichment target field. */
    private static final String INTO = "result";

    /** REST path. */
    private static final String PATH = "/summaries";

    /** Table name. */
    private static final String TABLE = "summary";

    /** Discriminator. */
    private static final String DTYPE = "dtype";

    /** Inheritance marker. */
    private static final String INHERITANCE_NONE = "NONE";

    /** HTTP service name. */
    private static final String SERVICE = "billing";

    /** The notification recipient template. */
    private static final String RECIPIENT_TEMPLATE = "ops@example.com";

    /** The notification subject template. */
    private static final String SUBJECT_TEMPLATE = "Summary ready";

    /** The notification body template referencing an entity field. */
    private static final String BODY_TEMPLATE = "{result}";

    /** The boxed UUID id type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The persisted super-call fragment shared across assertions. */
    private static final String SUPER_SAVE = "ServiceSave.super.saveVersioned(model)";

    /** The unwrapped-body fragment the side-effect chain works on. */
    private static final String UNWRAP_BODY = "result = versioned.body()";

    /** The rewrapped-result return fragment shared across assertions. */
    private static final String RETURN_RESULT = "<>(result, versioned.snapshot())";

    @Test
    void shouldResolveAiEnrichWhenAiPairedWithStore() {

        final StoreKeepingSideEffects effects = StoreKeepingSideEffects.of(aiMetadata());

        assertThat(effects.isPresent()).isTrue();
        assertThat(effects.hasAiEnrich()).isTrue();
        assertThat(effects.hasHttpCall()).isFalse();
        assertThat(effects.hasMessagingPublish()).isFalse();
    }

    @Test
    void shouldResolveNothingWhenStoreOnly() {

        final StoreKeepingSideEffects effects = StoreKeepingSideEffects.of(storeOnlyMetadata());

        assertThat(effects.isPresent()).isFalse();
    }

    @Test
    void shouldEnrichAndRePersistOnSaveWhenAiStoreKeeping() {

        final String save = generateSave(aiMetadata());

        assertThat(save).contains(SUPER_SAVE);
        assertThat(save).contains("aiCompletionPort.complete(");
        assertThat(save).contains("getOutputPortSave().save(result.toBuilder().result(aiResult).build())");
        assertThat(save).contains("<>(enriched, versioned.snapshot())");
    }

    @Test
    void shouldCallDownstreamOnSaveWhenHttpStoreKeeping() {

        final String save = generateSave(httpMetadata());

        assertThat(save).contains(SUPER_SAVE);
        assertThat(save).contains("afterCommitRunner.run(() -> httpClient.send(");
        assertThat(save).contains(".POST");
        assertThat(save).contains(RETURN_RESULT);
    }

    @Test
    void shouldPublishEventOnSaveWhenMessagingStoreKeeping() {

        final String save = generateSave(messagingMetadata());

        assertThat(save).contains(SUPER_SAVE);
        assertThat(save).contains("SummaryCreatedEvent(result)");
        assertThat(save).contains(UNWRAP_BODY);
        assertThat(save).contains(RETURN_RESULT);
    }

    private static String generateSave(final EntityMetadata metadata) {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(ENTITY_NAME + "Service").addModifiers(Modifier.PUBLIC);
        ServiceSideEffectWeave.weave(builder, metadata, ServiceSideEffectWeave.CacheAnnotationLookup.NONE);
        return builder.build().methodSpecs.stream()
            .filter(method -> "saveVersioned".equals(method.name))
            .map(MethodSpec::toString)
            .findFirst()
            .orElse("");
    }

    private static EntityMetadata aiMetadata() {

        final AiDirective directive
            = new AiDirective("summarizer", AiCapability.COMPLETION, "Summarize: {body}", "", INTO, false);
        return metadata(EnumSet.of(OutputAdapterKind.AI, OutputAdapterKind.JPA), directive, null, null);
    }

    private static EntityMetadata httpMetadata() {

        return metadata(EnumSet.of(OutputAdapterKind.HTTP, OutputAdapterKind.JPA), null, SERVICE, PATH);
    }

    private static EntityMetadata messagingMetadata() {

        return metadata(EnumSet.of(OutputAdapterKind.MESSAGING, OutputAdapterKind.JPA), null, null, null);
    }

    private static EntityMetadata storeOnlyMetadata() {

        return metadata(EnumSet.of(OutputAdapterKind.JPA), null, null, null);
    }

    private static EntityMetadata metadata(
        final Set<OutputAdapterKind> outputs, final AiDirective directive, final String httpService,
        final String httpPath) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), outputs,
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, httpService, httpPath, directive);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(resultProperty()), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence(TABLE, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DTYPE, ""), PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }

    private static PropertyDescriptor resultProperty() {

        return new PropertyDescriptor(INTO, (TypeName) ClassName.get("java.lang", "String"), List.of(), false, false,
            false, null);
    }

    private static EntityMetadata notificationMetadata() {

        final NotificationDirective directive = new NotificationDirective(EnumSet.of(NotificationChannel.MAIL),
            RECIPIENT_TEMPLATE, SUBJECT_TEMPLATE, BODY_TEMPLATE, "");
        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST),
            EnumSet.of(OutputAdapterKind.NOTIFICATION, OutputAdapterKind.JPA), EnumSet.noneOf(CrudOperation.class),
            BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null, directive);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(resultProperty()), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence(TABLE, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DTYPE, ""), PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }

    @Test
    void shouldResolveNotificationSendWhenNotificationPairedWithStore() {

        final StoreKeepingSideEffects effects = StoreKeepingSideEffects.of(notificationMetadata());

        assertThat(effects.isPresent()).isTrue();
        assertThat(effects.hasNotificationSend()).isTrue();
        assertThat(effects.hasHttpCall()).isFalse();
        assertThat(effects.hasAiEnrich()).isFalse();
    }

    @Test
    void shouldSendAfterCommitOnSaveWhenNotificationStoreKeeping() {

        final String save = generateSave(notificationMetadata());

        assertThat(save).contains(SUPER_SAVE);
        assertThat(save).as("defers the send until the write commits")
            .contains("afterCommitRunner.run(() -> notificationPort.notify(");
        assertThat(save).as("selects the declared channel").contains("NotificationChannel.MAIL");
        assertThat(save).as("renders the body from the persisted model").contains("result.getResult()");
        assertThat(save).contains(RETURN_RESULT);
    }
}
