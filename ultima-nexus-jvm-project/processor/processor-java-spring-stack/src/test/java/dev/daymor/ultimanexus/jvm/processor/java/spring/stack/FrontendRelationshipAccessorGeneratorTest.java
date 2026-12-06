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

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontendRelationshipAccessorGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendRelationshipAccessorGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Frontend subpackage the accessor is emitted into. */
    private static final String FRONTEND_PACKAGE = "com.example.frontend";

    /** Source simple name of the owner entity. */
    private static final String ENTITY_NAME = "Company";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The generated typed-client type the accessor delegates to. */
    private static final ClassName CLIENT_TYPE = ClassName.get("com.example.client", "CompanyClient");

    /** The generated accessor simple name. */
    private static final String ACCESSOR_NAME = "CompanyFrontendRelationshipAccessor";

    /** The {@code java.util} package the JDK types are drawn from. */
    private static final String JAVA_UTIL = "java.util";

    /** The UUID id type the entities are keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get(JAVA_UTIL, "UUID");

    /** The inheritance discriminator the builder requires. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The linkable relationship field name. */
    private static final String TAGS = "tags";

    @Test
    void shouldEmitComponentImplementingTheNeutralRelationshipSeamOverTheClient() {

        final String code = generate(true);

        assertThat(code).as("package").contains("package com.example.frontend");
        assertThat(code).as("spring component").contains("@Component");
        assertThat(code).as("implements the neutral seam").contains("implements FrontendRelationshipAccessor<UUID>");
        assertThat(code).as("holds the transport").contains("private final ClientTransport transport");
    }

    @Test
    void shouldOfferOnlyLinkableRelations() {

        final String code = generate(true);

        assertThat(code).as("the linkable relation is offered").contains("return List.of(\"tags\")");
    }

    @Test
    void shouldDelegateLinkAndUnlinkToTheClientCoercingTheTargetId() {

        final String code = generate(true);

        assertThat(code).as("link delegates to the client, coercing the target id")
            .contains("case \"tags\" -> new CompanyClient(transport).linkTags(ownerId, UUID.fromString(targetId))");
        assertThat(code).as("unlink delegates to the client, coercing the target id")
            .contains("case \"tags\" -> new CompanyClient(transport).unlinkTags(ownerId, UUID.fromString(targetId))");
        assertThat(code).as("rejects an unknown relation").contains("Unknown relation: ");
    }

    @Test
    void shouldReportNoLinkableRelationsWhenLinkingDisabled() {

        assertThat(FrontendRelationshipAccessorGenerator.hasLinkableRelations(metadata(false)))
            .as("a non-linkable relationship is not surfaced")
            .isFalse();
    }

    private static String generate(final boolean linkable) {

        return new FrontendRelationshipAccessorGenerator(metadata(linkable), PROCESSOR_NAME, CLIENT_TYPE,
            FRONTEND_PACKAGE, ACCESSOR_NAME).generate().toString();
    }

    private static EntityMetadata metadata(final boolean linkable) {

        final RelationshipCodegen codegen = new RelationshipCodegen(true, true, true, linkable, false, false, true);
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY, ClassName.get(PACKAGE_NAME, "TagEntity"),
                ClassName.get(PACKAGE_NAME, "Tag")),
            new RelationshipMapping(false, "", "companies", false),
            new RelationshipPersistence(false, List.of(), "", false), codegen);
        final PropertyDescriptor property = new PropertyDescriptor(TAGS, ClassName.get(JAVA_UTIL, "Set"), List.of(),
            false, false, false, relationship);

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "CompanyEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(property), List.of())
            .api(CrudOperationSet.all(), "/companies")
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
