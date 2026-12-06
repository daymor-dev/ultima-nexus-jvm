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

import dev.daymor.ultimanexus.jvm.annotation.AiCapability;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AiDirective;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AiOutputAdapterGenerator} — the store-free AI output
 * adapter that calls a model on the write path instead of persisting.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AiOutputAdapterGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Summary";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The logical model the writes call. */
    private static final String MODEL = "summarizer";

    /** The result field the completion is written into. */
    private static final String INTO = "result";

    @Test
    void shouldCallCompletionPortAndWriteResultWhenGenerating() {

        final AiDirective directive
            = new AiDirective(MODEL, AiCapability.COMPLETION, "Summarize: {body}", "", INTO, false);

        final String code = render(new AiOutputAdapterGenerator(metadata(), PROCESSOR_NAME, directive).generate());

        assertThat(code).as("class").contains("class SummaryPersistenceAdapter");
        assertThat(code).as("component").contains("@Component");
        assertThat(code).as("save port").contains("OutputPortSave<SummaryEntity>");
        assertThat(code).as("completion port field").contains("AiCompletionPort aiCompletionPort");
        assertThat(code).as("id assigned on save").contains("UUID.randomUUID()");
        assertThat(code).as("prompt rendered from fields")
            .contains("AiPrompt.of(\"summarizer\", \"Summarize: \" + withId.getBody())");
        assertThat(code).as("result written into field").contains("withId.toBuilder().result(aiResult).build()");
    }

    @Test
    void shouldCallStructuredPortWhenCapabilityIsStructured() {

        final AiDirective directive
            = new AiDirective(MODEL, AiCapability.STRUCTURED, "Classify: {body}", "", INTO, false);

        final String code = render(new AiOutputAdapterGenerator(metadata(), PROCESSOR_NAME, directive).generate());

        assertThat(code).as("structured port field").contains("AiStructuredPort aiStructuredPort");
        assertThat(code).as("typed completion call").contains("aiStructuredPort.complete(");
    }

    private static String render(final List<JavaFile> files) {

        final StringBuilder sb = new StringBuilder();

        for (final JavaFile file: files) {

            sb.append(file.toString());
        }
        return sb.toString();
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "SummaryEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/summaries")
            .persistence("summary", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
