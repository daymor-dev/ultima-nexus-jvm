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
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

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
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the change-feed subscription {@link KmpClientGenerator} emits for an {@code @ExposeStream} entity.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpChangeFeedTest {

    /** Source package of the entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** The UUID id type the entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The runtime package the generated client imports from. */
    private static final String RUNTIME = "import dev.daymor.ultimanexus.kmp.client.";

    /** The simple name of the entity. */
    private static final String ENTITY = "Company";

    /** The runtime function the subscription is written with. */
    private static final String CHANGE_FEED = "changeFeed";

    private static String generate(final boolean streamed) {

        return new KmpClientGenerator(metadata(streamed), "companies", "", QueryConfig.disabled(),
            ProjectionConfig.disabled(), ClientCapabilities.none()).generate();
    }

    @Test
    void shouldGenerateNoChangesFunctionWhenTheEntityHasNoStream() {

        assertThat(generate(false)).doesNotContain("fun changes(").doesNotContain(CHANGE_FEED).doesNotContain("Flow");
    }

    @Test
    void shouldGenerateTheChangeFeedSubscriptionWhenTheEntityExposesItsStream() {

        assertThat(generate(true)).contains("public fun changes(")
            .contains("reconnect: KmpReconnectPolicy = KmpReconnectPolicy(),")
            .contains("resumeFrom: String? = null,")
            .contains("onConnection: (KmpStreamConnection) -> Unit = {},")
            .contains("): Flow<KmpChange<com.example.CompanyEntity>> =")
            .contains("transport.changeFeed<com.example.CompanyEntity>(");
    }

    @Test
    void shouldSubscribeAtTheStreamPathOfTheResourceThroughTheClientsService() {

        final String source = generate(true);

        assertThat(source).contains("pathTemplate = \"/companies/stream\",")
            .contains("service = SERVICE,")
            .contains("method = KmpHttpMethod.GET,");
    }

    @Test
    void shouldImportTheRuntimeTypesTheSubscriptionIsWrittenIn() {

        assertThat(generate(true)).contains(RUNTIME + "KmpChange")
            .contains(RUNTIME + "KmpReconnectPolicy")
            .contains(RUNTIME + "KmpStreamConnection")
            .contains(RUNTIME + CHANGE_FEED)
            .contains("import kotlinx.coroutines.flow.Flow");
    }

    @Test
    void shouldKeepTheOtherOperationsOfTheClientWhenTheEntityStreams() {

        assertThat(generate(true)).contains("public suspend fun findById(");
    }

    private static EntityMetadata metadata(final boolean streamed) {

        final Set<InputAdapterKind> inputs = EnumSet.of(InputAdapterKind.REST);

        if (streamed) {

            inputs.add(InputAdapterKind.STREAM);
        }
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY, ClassName.get(PACKAGE_NAME, ENTITY),
                ClassName.get(PACKAGE_NAME, "CompanyEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/companies")
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(inputs, EnumSet.of(OutputAdapterKind.JPA)))
            .build();
    }
}
