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

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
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
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TypedClientGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TypedClientGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Company";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The logical service the client targets. */
    private static final String SERVICE = "companies";

    /** The REST path the entity is exposed at. */
    private static final String PATH = "/companies";

    @Test
    void shouldGenerateClientLandingInClientSubPackageOverTransport() {

        final String code = new TypedClientGenerator(metadata(CrudOperationSet.all()), PROCESSOR_NAME, SERVICE, "",
            QueryConfig.disabled(), ProjectionConfig.disabled(), StoreFileConfigs.none()).generate().toString();

        assertThat(code).as("package").contains("package com.example.client");
        assertThat(code).as("class").contains("public final class CompanyClient");
        assertThat(code).as("transport field").contains("private final ClientTransport transport");
        assertThat(code).as("constructor injects transport").contains("public CompanyClient(final ClientTransport");
    }

    @Test
    void shouldGenerateTypedMethodPerOperationWhenAllOperationsEnabled() {

        final String code = new TypedClientGenerator(metadata(CrudOperationSet.all()), PROCESSOR_NAME, SERVICE, "",
            QueryConfig.disabled(), ProjectionConfig.disabled(), StoreFileConfigs.none()).generate().toString();

        assertThat(code).as("save posts the request body").contains("ClientMethod.POST");
        assertThat(code).as("findById binds the id path variable").contains(".pathVariable(\"id\", id)");
        assertThat(code).as("findById decodes the response").contains("response.body()");
        assertThat(code).as("delete is bodiless").contains("ClientMethod.DELETE");
        assertThat(code).as("update uses PUT").contains("ClientMethod.PUT");
        assertThat(code).as("patch uses PATCH").contains("ClientMethod.PATCH");
        assertThat(code).as("findAll returns a typed page taking the filter and paging")
            .contains("public ClientPage<CompanyEntity> findAll(final CompanyFilterRequest filter");
        assertThat(code).as("findAll flattens the filter's or flag").contains(".queryParameter(\"or\", filter.or())");
        assertThat(code).as("findAll sends paging").contains(".queryParameter(\"page\", page)");
        assertThat(code).as("count takes the filter, returns a long")
            .contains("public Long count(final CompanyFilterRequest filter)");
        assertThat(code).as("existsById returns a boolean from the response status")
            .contains("public boolean existsById")
            .contains(".isSuccess()");
        assertThat(code).as("paths are prefixed with the resource base").contains("\"/companies/{id}\"");
    }

    @Test
    void shouldTargetServiceAndDerivedPathWhenNoBasePathOverride() {

        final String code = new TypedClientGenerator(metadata(CrudOperationSet.of("SAVE")), PROCESSOR_NAME, SERVICE, "",
            QueryConfig.disabled(), ProjectionConfig.disabled(), StoreFileConfigs.none()).generate().toString();

        assertThat(code).as("service name is used").contains("\"companies\"");
    }

    // The JVM transport cannot resolve a request without sending it, so the resolve-only reference
    // planned beside each download is skipped here while every sending method is kept.
    @Test
    void shouldOmitTheReferenceCompanionWhenAttachmentsAreDeclared() {

        final StoreFileConfigs attachments
            = new StoreFileConfigs(List.of(StoreFileConfig.single("", "", List.of(), FileDisposition.AUTO),
                new StoreFileConfig(true, "artwork", "", "", List.of(), FileDisposition.AUTO)));

        final String code = new TypedClientGenerator(metadata(CrudOperationSet.all()), PROCESSOR_NAME, SERVICE, "",
            QueryConfig.disabled(), ProjectionConfig.disabled(), attachments).generate().toString();

        assertThat(code).contains("public UUID uploadArtworkFile(", "public ClientFile downloadArtworkFile(")
            .doesNotContain("FileUrl(", "fileUrl(");
    }

    @Test
    void shouldSendEveryOwnerAsRepeatedQueryKeyWhenListingManyOwnersFiles() {

        final StoreFileConfigs attachments
            = new StoreFileConfigs(List.of(StoreFileConfig.single("", "", List.of(), FileDisposition.AUTO)));

        final String code = new TypedClientGenerator(metadata(CrudOperationSet.all()), PROCESSOR_NAME, SERVICE, "",
            QueryConfig.disabled(), ProjectionConfig.disabled(), attachments).generate().toString();

        assertThat(code).contains("listFilesByOwners(final List<UUID> ownerIds)")
            .contains(".queryParameters(\"ownerIds\", ownerIds)")
            .contains("\"/companies/files/by-owners\"");
    }

    @Test
    void shouldReturnTheOneTimeSecretWhenRotatingTheWebhookSecret() {

        final ClientCapabilities capabilities = new ClientCapabilities(StoreFileConfigs.none(), ExportConfig.disabled(),
            HistoryConfig.disabled(), PersonalDataConfig.disabled(),
            new WebhookSubscribableConfig(true, List.of("Company.CREATED"), "", true), false);

        final String code = new TypedClientGenerator(metadata(CrudOperationSet.all()), PROCESSOR_NAME, SERVICE, "",
            QueryConfig.disabled(), ProjectionConfig.disabled(), capabilities).generate().toString();

        // The rotation's answer is the only time the new secret is disclosed, so the client must hand it back.
        assertThat(code).as("rotation returns the secret")
            .contains("public WebhookSecret rotateWebhookSecret(final String subscriptionId)")
            .contains(".responseType(WebhookSecret.class)")
            .contains("return (WebhookSecret) response.body()");
    }

    private static EntityMetadata metadata(final CrudOperationSet ops) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "CompanyEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(ops, PATH)
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
