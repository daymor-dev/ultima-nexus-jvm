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
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the reactive link controller of a link to an owned target resolves the
 * caller's scope over that target.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ManyToManyControllerGeneratorOwnedTargetTest {

    /** The mixin resolving a controller's scope from a policy. */
    private static final String OWNED_CONTROLLER = "ReactiveOwnedController";

    /** The target's quoted owner column. */
    private static final String OWNER_COLUMN = "\"owner\"";

    /** The target's simple name. */
    private static final String TAG = "Tag";

    @Test
    void shouldResolveTheScopeFromTheTargetsPolicy() {

        final String source = generate(new TargetAccess(TAG, OWNER_COLUMN, "", List.of("LISTENER"), false));

        // The framework link endpoints hand this scope to the service, which refuses another's tag.
        assertThat(source).contains("implements ReactiveControllerLink<")
            .contains(OWNED_CONTROLLER)
            .contains("this.ownershipPolicy = ownershipRegistry.policyFor(\"Tag\").orElseThrow()");
    }

    @Test
    void shouldReadTheLinkedTargetsWithinTheCallersScope() {

        final String source = generate(new TargetAccess(TAG, OWNER_COLUMN, "", List.of(), false));

        assertThat(source).contains("scoped(scope -> companyTagService.findLinked(scope, id, query))")
            .contains("scoped(scope -> companyTagService.countAllLinked(scope, id))");
    }

    @Test
    void shouldLeaveLinkToUnownedTargetUnscoped() {

        assertThat(generate(TargetAccess.NONE)).doesNotContain(OWNED_CONTROLLER)
            .contains("ReactorFlow.toFlux(companyTagService.findLinked(id, query))");
    }

    private static String generate(final TargetAccess access) {

        final RelationshipDescriptor rel = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY,
                ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "TagEntity"),
                ClassName.get(GeneratorTestHelper.PACKAGE_NAME, TAG)),
            new RelationshipMapping(false, "", "companies", false),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(true, true, false, true, false, false, false), access);

        return new ManyToManyControllerGenerator(GeneratorTestHelper.reactiveMetadata(CrudOperationSet.all()), rel,
            ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanyTagInputAdapter"),
            ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanyTagEntity"),
            ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanyTagKey"), GeneratorTestHelper.PROCESSOR_NAME)
            .generate()
            .toString();
    }
}
