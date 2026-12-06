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
import com.squareup.javapoet.JavaFile;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontendIndexWriter} covering the once-per-app landing
 * index emission across the two rendering backends.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendIndexWriterTest {

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The showcase entity source package. */
    private static final String PACKAGE_NAME = "com.example";

    /** The htmx backend key. */
    private static final String HTMX = "htmx";

    /** The showcase entity simple name. */
    private static final String ENTITY_NAME = "Order";

    /** The JDK package holding the id type. */
    private static final String JAVA_UTIL = "java.util";

    /** The id type simple name. */
    private static final String UUID = "UUID";

    /** The Vaadin root registrar the writer emits. */
    private static final String REGISTRAR = "GeneratedIndexRouteRegistrar";

    /** The htmx root controller the writer emits. */
    private static final String CONTROLLER = "GeneratedIndexController";

    @Test
    void shouldEmitNothingWhenNoFrontendEntityRecorded() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FrontendIndexWriter writer = new FrontendIndexWriter(PROCESSOR_NAME);

        writer.writeOnceIfReady(environment, origin());

        assertThat(environment.recorded().written()).isEmpty();
    }

    @Test
    void shouldEmitBothIndexArtefactsWhenBothBackendsRecorded() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FrontendIndexWriter writer = new FrontendIndexWriter(PROCESSOR_NAME);
        writer.record(metadata(List.of("vaadin", HTMX)), StoreFileConfigs.none());

        writer.writeOnceIfReady(environment, origin());

        assertThat(environment.recorded().written()).extracting(JavaFile::toString)
            .anySatisfy(source -> assertThat(source).contains(REGISTRAR))
            .anySatisfy(source -> assertThat(source).contains(CONTROLLER)
                .contains("\"/ui\"")
                .contains("ultima-nexus-frontend/index"));
    }

    @Test
    void shouldEmitOnlyTheHtmxControllerWhenOnlyHtmxRecorded() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FrontendIndexWriter writer = new FrontendIndexWriter(PROCESSOR_NAME);
        writer.record(metadata(List.of(HTMX)), StoreFileConfigs.none());

        writer.writeOnceIfReady(environment, origin());

        assertThat(environment.recorded().written()).singleElement()
            .extracting(JavaFile::toString, as(InstanceOfAssertFactories.STRING))
            .contains(CONTROLLER)
            .doesNotContain(REGISTRAR);
    }

    private static SourceType origin() {

        return FakeSourceType.of(PACKAGE_NAME + '.' + ENTITY_NAME, SourceShape.RECORD, List.of(), List.of());
    }

    private static EntityMetadata metadata(final List<String> backends) {

        final AdapterPlan adapterPlan = new AdapterPlan(Set.of(InputAdapterKind.REST), Set.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null,
            FrontendDirective.of("", "SERVICE", backends, false, false));
        final ClassName entityType = ClassName.get(PACKAGE_NAME, ENTITY_NAME);
        final ClassName uuidType = ClassName.get(JAVA_UTIL, UUID);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, entityType, entityType)
            .idTypeInfo(uuidType, uuidType)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/orders")
            .persistence("order", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }
}
