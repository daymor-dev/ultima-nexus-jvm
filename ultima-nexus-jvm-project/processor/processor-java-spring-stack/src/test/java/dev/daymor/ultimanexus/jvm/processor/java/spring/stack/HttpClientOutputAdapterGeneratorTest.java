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
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link HttpClientOutputAdapterGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HttpClientOutputAdapterGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Invoice";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The logical service the writes target. */
    private static final String SERVICE = "billing";

    /** The request path the writes target. */
    private static final String PATH = "/invoices";

    @Test
    void shouldCallHttpServiceInsteadOfPersistingWhenGenerating() {

        final List<JavaFile> files = new HttpClientOutputAdapterGenerator(metadata(CrudOperationSet.all(), UUID_TYPE),
            PROCESSOR_NAME, SERVICE, PATH).generate();
        final StringBuilder builder = new StringBuilder();

        for (final JavaFile file: files) {

            builder.append(file.toString());
        }
        final String code = builder.toString();

        assertThat(code).as("class").contains("class InvoicePersistenceAdapter");
        assertThat(code).as("component").contains("@Component");
        assertThat(code).as("save port").contains("OutputPortSave<InvoiceEntity>");
        assertThat(code).as("client field").contains("HttpClientPort httpClient");
        assertThat(code).as("id assigned on save").contains("UUID.randomUUID()");
        assertThat(code).as("post on save")
            .contains("httpClient.send(HttpRequest.of(HttpMethod.POST, \"billing\", \"/invoices\", withId)");
        assertThat(code).as("put on update").contains("HttpMethod.PUT, \"billing\", \"/invoices\" + \"/\" + id");
        assertThat(code).as("delete on delete")
            .contains("HttpMethod.DELETE, \"billing\", \"/invoices\" + \"/\" + id, null");
        assertThat(code).as("exists is always true").contains("return true");
    }

    private static EntityMetadata metadata(final CrudOperationSet ops, final ClassName idType) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "InvoiceEntity"))
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(ops, PATH)
            .persistence("invoice", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
