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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Resolves the {@link HateoasRelationshipLinkPlan} for an entity that
 * advertises a singular {@code @Relationship} HATEOAS link.
 *
 * <p>
 * The generated {@code FTHateoasRelationshipLinksTest} seeds the link
 * target through the target's {@code {Target}TestDataBuilder}, so the
 * suite only applies when the target type itself carries
 * {@code @GenerateTests} (which produces that builder). When the target
 * has no generated test-data builder the plan resolves to {@code null}
 * and the suite is not mixed in — the relationship-link edge stays a
 * hand-written test alongside the un-instrumented target.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class HateoasRelationshipLinkPlanResolver {

    /** Fully-qualified name of the {@code @GenerateTests} annotation. */
    private static final String GENERATE_TESTS_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateTests";

    private HateoasRelationshipLinkPlanResolver() {

        // Not instantiable
    }

    /**
     * Resolves the singular-relationship HATEOAS-link seed plan, or
     * {@code null} when the entity has no such advertised link or the
     * target is not seedable through a generated test-data builder.
     *
     * @param  metadata    the resolved entity metadata
     * @param  environment the source environment
     * @return             the resolved plan, or {@code null}
     */
    static @Nullable
        HateoasRelationshipLinkPlan resolve(final EntityMetadata metadata, final SourceEnvironment environment) {

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (isSeedableSingularLink(relationship, environment)) {

                final ClassName target = relationship.targetSourceType();
                final String hrefFragment = relationship.targetRestPath() + "/";
                return new HateoasRelationshipLinkPlan(property.fieldName(), target, hrefFragment);
            }
        }
        return null;
    }

    private static boolean isSeedableSingularLink(
        final @Nullable RelationshipDescriptor relationship, final SourceEnvironment environment) {

        return relationship != null
            && relationship.hateoasLink()
            && relationship.isToOne()
            && relationship.find()
            && targetHasTestDataBuilder(relationship.targetSourceType(), environment);
    }

    private static boolean targetHasTestDataBuilder(final ClassName target, final SourceEnvironment environment) {

        return environment.findType(target.canonicalName())
            .filter(declaration -> declaration.hasAnnotation(GENERATE_TESTS_FQN))
            .isPresent();
    }
}
