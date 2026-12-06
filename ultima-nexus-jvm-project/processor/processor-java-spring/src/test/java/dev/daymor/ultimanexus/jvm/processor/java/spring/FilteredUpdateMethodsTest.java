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
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies what a filtered replacement keeps of a matched row.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FilteredUpdateMethodsTest {

    /** The package of the fixture types. */
    private static final String PACKAGE = "com.example";

    /** The collection the other side maps. */
    private static final String STEPS = "steps";

    @Test
    void shouldKeepTheRowsCollectionWhenTheOtherSideMapsIt() {

        final EntityMetadata metadata = metadataWith(collection("reminder"));

        final String source = FilteredUpdateMethods.rebuildWithIdentity(metadata).toString();

        assertThat(source).contains(".steps(row.getSteps())");
    }

    @Test
    void shouldLeaveCollectionThisSideOwnsToTheTemplate() {

        final EntityMetadata metadata = metadataWith(collection(""));

        final String source = FilteredUpdateMethods.rebuildWithIdentity(metadata).toString();

        assertThat(source).doesNotContain("row.getSteps()");
    }

    private static EntityMetadata metadataWith(final PropertyDescriptor property) {

        return GeneratorTestHelper.metadata(CrudOperationSet.all(), List.of(property), SourceKind.RECORD);
    }

    private static PropertyDescriptor collection(final String mappedBy) {

        final ClassName step = ClassName.get(PACKAGE, "Step");
        final RelationshipDescriptor relationship
            = new RelationshipDescriptor(
                new RelationshipKind(RelationshipDescriptor.Type.ONE_TO_MANY, ClassName.get(PACKAGE, "StepEntity"),
                    step),
                new RelationshipMapping(!mappedBy.isEmpty(), mappedBy, STEPS, false),
                new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);

        return new PropertyDescriptor(STEPS, ParameterizedTypeName.get(ClassName.get(Set.class), step), List.of(),
            false, false, false, relationship);
    }
}
