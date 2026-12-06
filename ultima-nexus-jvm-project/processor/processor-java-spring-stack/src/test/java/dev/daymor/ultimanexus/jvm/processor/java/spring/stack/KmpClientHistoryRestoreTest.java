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

import java.util.EnumSet;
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
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalDataConfig;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the audit-trail operations of the generated multiplatform client: reading the trail, one revision,
 * and restoring a revision.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpClientHistoryRestoreTest {

    /** The example package literal. */
    private static final String EXAMPLE_PACKAGE = "com.example";

    /** The company literal. */
    private static final String COMPANY = "Company";

    /** The uuid type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The single-revision read's declaration. */
    private static final String READ_ONE = "public suspend fun historyAt(";

    /** The restore call's path template. */
    private static final String RESTORE_PATH = "pathTemplate = \"/companies/{id}/history/{revision}/restore\"";

    /** The restore call's name. */
    private static final String RESTORE_NAME = "restoreRevision";

    /** The restore call's declaration. */
    private static final String RESTORE = "public suspend fun restoreRevision(";

    @Test
    void shouldRestoreRevisionThroughItsRouteWhenEntityIsReplacedOverRest() {

        // Act
        final String source = generate(CrudOperationSet.all(), true);

        // Assert
        assertThat(source).contains("public suspend fun history(")
            .contains(READ_ONE)
            .contains(RESTORE)
            .contains("method = KmpHttpMethod.POST")
            .contains(RESTORE_PATH)
            .contains("pathVariables = mapOf(\"id\" to id, \"revision\" to revision.toString())");
        final String restore = source.substring(source.indexOf(RESTORE));
        assertThat(restore.substring(0, restore.indexOf("\n    }\n")))
            .as("the versioned restore is conditional and retry-safe, and answers the restored entity")
            .contains("revision: Long,")
            .contains("ifMatch: String? = null,")
            .contains("idempotencyKey: String? = null,")
            .contains("headers = ifMatchHeaders(ifMatch) + idempotencyKeyHeaders(idempotencyKey),")
            .contains("CompanyEntity? {");
    }

    // A reactive-only entity is replaced over its reactive REST controller, so its trail offers the restore as well.
    @Test
    void shouldRestoreRevisionThroughItsRouteWhenEntityIsReplacedOverReactiveRest() {

        // Act
        final String source = generate(CrudOperationSet.all(), true, InputAdapterKind.REACTIVE_REST);

        // Assert
        assertThat(source).contains(RESTORE).contains(RESTORE_PATH);
    }

    @Test
    void shouldOfferNoRestoreWhenEntityHasNoReplace() {

        // Act
        final String source = generate(CrudOperationSet.of("SAVE", "FIND_BY_ID"), true);

        // Assert
        assertThat(source).contains(READ_ONE).doesNotContain(RESTORE_NAME);
    }

    @Test
    void shouldOfferNoTrailCallWhenHistoryIsNotExposed() {

        // Act
        final String source = generate(CrudOperationSet.all(), false);

        // Assert
        assertThat(source).doesNotContain("historyAt").doesNotContain(RESTORE_NAME);
    }

    private static String generate(final CrudOperationSet operations, final boolean exposed) {

        return generate(operations, exposed, InputAdapterKind.REST);
    }

    private static
        String generate(final CrudOperationSet operations, final boolean exposed, final InputAdapterKind input) {

        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(EXAMPLE_PACKAGE, COMPANY, ClassName.get(EXAMPLE_PACKAGE, COMPANY),
                ClassName.get(EXAMPLE_PACKAGE, "CompanyEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(operations, "/companies")
            .persistence("company", SourceKind.RECORD, PersistenceFlags.of(true, false, false),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(input), EnumSet.of(OutputAdapterKind.JPA)))
            .build();
        final ClientCapabilities capabilities = new ClientCapabilities(StoreFileConfigs.none(), ExportConfig.disabled(),
            new HistoryConfig(true, HistoryStrategy.SNAPSHOT, exposed, List.of()), PersonalDataConfig.disabled(),
            WebhookSubscribableConfig.disabled());

        return new KmpClientGenerator(metadata, "companies", "", QueryConfig.disabled(), ProjectionConfig.disabled(),
            capabilities).generate();
    }
}
