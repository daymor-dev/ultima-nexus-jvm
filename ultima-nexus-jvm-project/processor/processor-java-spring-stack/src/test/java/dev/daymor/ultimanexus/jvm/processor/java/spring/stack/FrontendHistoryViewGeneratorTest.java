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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontendHistoryViewGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendHistoryViewGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Album";

    /** The generated accessor simple name. */
    private static final String ACCESSOR_NAME = "AlbumHistoryFrontendAccessor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The service data-access binding. */
    private static final String SERVICE = "SERVICE";

    /** The client data-access binding. */
    private static final String CLIENT = "CLIENT";

    /** The generated Vaadin view simple name. */
    private static final String VIEW_NAME = "AlbumHistoryView";

    @Test
    void shouldEmitNothingForMultiplatformOnlyFrontendInReactiveApp() {

        final List<JavaFile> files = generate(true, SERVICE, List.of(FrontendViewModel.COMPOSE));

        assertThat(files).as("no server-side renderer, so no accessor and no view").isEmpty();
    }

    @Test
    void shouldEmitBlockingAccessorAndVaadinViewOverBlockingPort() {

        final List<JavaFile> files = generate(false, SERVICE, List.of(FrontendViewModel.VAADIN));

        assertThat(files).extracting(file -> file.typeSpec.name).containsExactly(ACCESSOR_NAME, VIEW_NAME);
        final String accessor = files.getFirst().toString();
        assertThat(accessor).contains("private final HistoryPort historyPort");
        assertThat(accessor).doesNotContain("ReactiveHistoryPort");
    }

    @Test
    void shouldEmitHtmxControllerForHtmxFrontend() {

        final List<JavaFile> files = generate(false, SERVICE, List.of(FrontendViewModel.HTMX));

        assertThat(files).extracting(file -> file.typeSpec.name)
            .containsExactly(ACCESSOR_NAME, "AlbumHistoryHtmxController");
    }

    @Test
    void shouldEmitReactiveAccessorOverReactivePortForReactiveVaadinFrontend() {

        final List<JavaFile> files = generate(true, SERVICE, List.of(FrontendViewModel.VAADIN));

        assertThat(files).extracting(file -> file.typeSpec.name).containsExactly(ACCESSOR_NAME, VIEW_NAME);
        final String accessor = files.getFirst().toString();
        assertThat(accessor).contains("private final ReactiveHistoryPort historyPort");
        assertThat(accessor).contains("ReactiveFrontendBridge.collect(historyPort.findRevisions(");
    }

    @Test
    void shouldKeepClientAccessorOverHttpWhateverTheStack() {

        final List<JavaFile> files = generate(true, CLIENT, List.of(FrontendViewModel.VAADIN));

        final String accessor = files.getFirst().toString();
        assertThat(accessor).contains("client.history(");
        assertThat(accessor).doesNotContain("HistoryPort");
    }

    private static
        List<JavaFile> generate(final boolean reactive, final String dataAccess, final List<String> backends) {

        final FrontendDirective directive = FrontendDirective.of("", dataAccess, backends, false, false);
        final EntityMetadata metadata = metadata(reactive, directive);
        final List<JavaFile> sink = new ArrayList<>();
        new FrontendHistoryViewGenerator(metadata, "test.Processor", new FrontendBinding(metadata, directive),
            FrontendViewModel.of(metadata, Set.of())).appendTo(sink, directive);
        return sink;
    }

    private static EntityMetadata metadata(final boolean reactive, final FrontendDirective directive) {

        Set<InputAdapterKind> inputs = Set.of(InputAdapterKind.REST);
        Set<OutputAdapterKind> outputs = Set.of(OutputAdapterKind.JPA);

        if (reactive) {

            inputs = Set.of(InputAdapterKind.REACTIVE_REST);
            outputs = Set.of(OutputAdapterKind.R2DBC);
        }
        final AdapterPlan plan = new AdapterPlan(inputs, outputs, EnumSet.noneOf(CrudOperation.class),
            BulkDeliverySemantic.ATOMIC, null, null, null, null, null, directive);
        final ClassName entityType = ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity");

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME), entityType)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/albums")
            .adapterPlan(plan)
            .build();
    }
}
