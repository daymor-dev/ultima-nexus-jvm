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
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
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
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveHttpClientOutputAdapterGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveHttpClientOutputAdapterGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Invoice";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "InvoiceEntity";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The request path the writes are sent to. */
    private static final String PATH = "/invoices";

    /** The logical service name the writes are sent to. */
    private static final String SERVICE = "billing";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The String scalar type. */
    private static final ClassName STRING_TYPE = ClassName.get("java.lang", "String");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The Flow-publisher return-type token. */
    private static final String FLOW_PUBLISHER = "Flow.Publisher";

    @Test
    void shouldImplementReactiveWritePortsWhenGenerating() {

        final String code = generate();

        assertThat(code).as("class").contains("class InvoicePersistenceAdapter");
        assertThat(code).as("stereotype").contains("@Component");
        assertThat(code).as("reactive client field").contains("ReactiveHttpClientPort httpClient");
        assertThat(code).as("save port").contains("ReactiveOutputPortSave<InvoiceEntity>");
        assertThat(code).as("update port").contains("ReactiveOutputPortUpdateById<UUID, InvoiceEntity>");
        assertThat(code).as("delete port").contains("ReactiveOutputPortDeleteById<UUID>");
    }

    @Test
    void shouldReturnFlowPublisherBridgingThroughWebClientPortWhenGenerating() {

        final String code = generate();

        assertThat(code).as("save returns Flow.Publisher").contains(FLOW_PUBLISHER + "<InvoiceEntity> save");
        assertThat(code).as("delete returns Flow.Publisher").contains(FLOW_PUBLISHER + "<Void> deleteById");
        assertThat(code).as("calls the reactive port").contains("httpClient.send(");
        assertThat(code).as("targets the service").contains(SERVICE);
        assertThat(code).as("bridges to Reactor").contains("ReactorFlow.toFlux");
        assertThat(code).as("bridges back to Flow").contains("ReactorFlow.toFlow");
    }

    private static String generate() {

        final List<JavaFile> files
            = new ReactiveHttpClientOutputAdapterGenerator(metadata(), PROCESSOR_NAME, SERVICE, PATH).generate();
        final StringBuilder sb = new StringBuilder();

        for (final JavaFile file: files) {

            sb.append(file.toString());
        }
        return sb.toString();
    }

    private static EntityMetadata metadata() {

        final AdapterPlan plan
            = new AdapterPlan(EnumSet.noneOf(InputAdapterKind.class), EnumSet.of(OutputAdapterKind.HTTP_REACTIVE),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, SERVICE, PATH);
        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor("reference", STRING_TYPE, List.of(), false, false, false, null));
        final TypeName idType = UUID_TYPE;
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(idType, idType)
            .propertyCatalog(scalars, List.of())
            .api(CrudOperationSet.all().writeOpsOnly(), PATH)
            .persistence("invoice", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
