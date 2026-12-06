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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests how the generated link service opens its write transactions: the reactive one through the injected
 * seam, since {@code @Transactional} cannot reach inside a {@code Flow.Publisher}; the blocking one through the
 * annotations its framework interface already carries.
 */
class ManyToManyStackGeneratorTransactionTest {

    /** The seam's type, as it appears in generated source. */
    private static final String SEAM = "ReactiveWriteTransaction";

    @Test
    void shouldHandTheReactiveLinkServiceTheWriteTransaction() {

        final String service = service(GeneratorTestHelper.reactiveMetadata(CrudOperationSet.all()));

        assertThat(service).as("injected").contains("final ReactiveWriteTransaction writeTransaction,");
        assertThat(service).as("the link guards resolved per link")
            .contains("ReactiveLinkGuard<")
            .contains("public List<ReactiveLinkGuard<")
            .contains("this.linkGuards = linkGuards;")
            .contains("return linkGuards.orderedStream().toList();");
        assertThat(service).as("exposed to the transactional defaults")
            .contains("public ReactiveWriteTransaction getWriteTransaction()");
    }

    @Test
    void shouldLeaveTheBlockingLinkServiceToItsAnnotations() {

        final String service = service(GeneratorTestHelper.metadata(CrudOperationSet.all()));

        assertThat(service).as("the blocking stack keeps @Transactional").doesNotContain(SEAM);
    }

    private static String service(final EntityMetadata metadata) {

        final RelationshipDescriptor rel = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY,
                ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "TagEntity"),
                ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "Tag")),
            new RelationshipMapping(false, "", "companies", false),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(true, true, false, true, false, false, false), TargetAccess.NONE);
        final ManyToManyStackGenerator generator = new ManyToManyStackGenerator(metadata, rel,
            ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanyTagRepository"),
            ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanyTagEntity"),
            ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanyTagKey"), GeneratorTestHelper.PROCESSOR_NAME,
            new JpaLinkOutputPortEmitter());

        return generator.generate()
            .stream()
            .filter(file -> file.typeSpec.name.equals(generator.serviceClassName().simpleName()))
            .map(JavaFile::toString)
            .findFirst()
            .orElseThrow();
    }
}
