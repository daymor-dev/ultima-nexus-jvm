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
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.SubResourceEndpoints;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that {@link SubResourceControllerGenerator} writes exactly the
 * endpoints it was told to, and builds the parent a create is filed under as
 * the type the child's domain holds it as.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SubResourceControllerGeneratorEndpointsTest {

    /** The field the child references its parent through. */
    private static final String PARENT_FIELD = "parent";

    /** The type a generated model holds the parent as: the related model, not its source record. */
    private static final ClassName PARENT_MODEL = ClassName.get("com.example", "ParentModel");

    @Test
    void shouldServeTheCountOnlyWhenTheInverseSideAskedForIt() {

        final String withCount = generate(new SubResourceEndpoints(true, true, false));
        final String withoutCount = generate(new SubResourceEndpoints(true, false, false));

        assertThat(withCount).as("the count is read through the child's own filtered count")
            .contains("@GetMapping(\"/count\")")
            .contains("companyInputAdapter.countFiltered(FilterRequest.of(relationship))");
        assertThat(withoutCount).doesNotContain("/count");
    }

    @Test
    void shouldGenerateNoCreateForReadTheParentDeclared() {

        final String source = generate(new SubResourceEndpoints(true, true, false));

        // A read declared on the parent's collection asks for no write: only SUB_RESOURCE does.
        assertThat(source).as("no write is generated for a read").doesNotContain("@PostMapping");
    }

    @Test
    void shouldBuildTheParentAsTheTypeTheChildsModelHoldsItAs() {

        final String source = generate(new SubResourceEndpoints(false, false, true));

        // The generated model holds the related model: an entity would not typecheck against it, and the
        // source record cannot be built from an id.
        assertThat(source).contains("final ParentModel parentRef = ParentModel.builder().id(parentId).build()")
            .contains("model -> model.toBuilder().parent(parentRef).build()");
    }

    @Test
    void shouldListInTheDeclaredOrderUnlessTheCallerSortsWhenTheParentOrdersItsChildren() {

        final String source = generate(new SubResourceEndpoints(true, false, false), "position");

        assertThat(source).contains("query.order().isUnsorted()")
            .contains("new FindAllQuery<>(query.request(), Order.by(Sort.asc(\"position\")), query.fetchPlan())")
            .contains("findAllFiltered(filter, query.order().isUnsorted()");
    }

    @Test
    void shouldListAsAskedWhenTheParentDeclaresNoOrder() {

        final String source = generate(new SubResourceEndpoints(true, false, false), "");

        assertThat(source).doesNotContain("Sort.asc").contains("findAllFiltered(filter, query)");
    }

    private static String generate(final SubResourceEndpoints endpoints) {

        return generate(endpoints, "");
    }

    private static String generate(final SubResourceEndpoints endpoints, final String orderBy) {

        final PropertyDescriptor parent = GeneratorTestHelper.manyToOneProperty(PARENT_FIELD, true);
        final EntityMetadata child
            = GeneratorTestHelper.metadata(CrudOperationSet.all(), List.of(parent), SourceKind.RECORD);
        final RelationshipDescriptor toParent
            = parent.relationship().withInverseReads(new InverseReads("companies", true, false, null, orderBy));

        return new SubResourceControllerGenerator(child, toParent, "/parents", GeneratorTestHelper.PROCESSOR_NAME,
            endpoints, PARENT_MODEL).generate().toString();
    }
}
