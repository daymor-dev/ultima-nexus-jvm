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

import java.util.List;
import java.util.Optional;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.ChildrenCreation;
import dev.daymor.ultimanexus.jvm.processor.common.ChildrenCreationRequirements;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.RequiredParents;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.RoundDeclarations;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Decides whether the suites covering {@code POST {parents}/with-{children}} are
 * mixed into a child's functional test, and emits the hooks they run through.
 *
 * <p>
 * The endpoint belongs to the child's stack, so the child's test covers it, when
 * the stack serves it at all - the same answer the controller was generated
 * from. The bodies are sampled from both entities' own metadata, which is why
 * the plan is resolved where the round's declarations are at hand. Rows are
 * counted through the entity manager, so only entities kept by JPA are covered,
 * and an entity whose rows need a parent of their own to be stored is left to
 * its own suites: a created child cannot be given one.
 * </p>
 *
 * {@snippet :
 * ChildrenCreationPlan plan = ChildrenCreationAccessMethods.resolve(metadata, round);
 *
 * ChildrenCreationAccessMethods.interfaces(plan).forEach(interfaces::add);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ChildrenCreationAccessMethods {

    /** The sibling collection's path, resolved from the tested entity's own. */
    private static final String SIBLING_PATH = "getBasePath().substring(0, getBasePath().lastIndexOf('/')) + $S";

    /** Counts the rows of an entity through the entity manager. */
    private static final String COUNT_ROWS = "select count(e) from %s e";

    private ChildrenCreationAccessMethods() {

        // Not instantiable
    }

    /**
     * Resolves what the child's test covers.
     *
     * @param  child the child entity metadata
     * @param  round the round's declarations
     * @return       the plan, or {@code null} when the child's stack serves no creation with its children or the
     *               entities cannot be sampled
     */
    static @Nullable ChildrenCreationPlan resolve(final EntityMetadata child, final RoundDeclarations round) {

        ChildrenCreationPlan resolved = null;

        if (child.adapterPlan().hasJpaOutput()) {

            for (final PropertyDescriptor property: child.properties()) {

                if (resolved == null) {

                    resolved = planFor(child, property, round);
                }
            }
        }
        return resolved;
    }

    private static @Nullable ChildrenCreationPlan planFor(
        final EntityMetadata child, final PropertyDescriptor property, final RoundDeclarations round) {

        final ChildrenCreation creation = creationOf(property);

        if (creation == null || !ChildrenCreationRequirements.unserved(child, property, creation).isEmpty()) {

            return null;
        }
        final Optional<EntityMetadata> parent
            = round.metadataOf(creation.parentSource()).filter(ChildrenCreationAccessMethods::sampleable);

        if (parent.isEmpty() || hasOtherRequiredParent(child, property)) {

            return null;
        }
        return new ChildrenCreationPlan(property.relationship().targetRestPath(), creation.pathSegment(),
            creation.parentField(), creation.collection(), property.relationship().targetEntityType(),
            samples(child, parent.get()));
    }

    private static @Nullable ChildrenCreation creationOf(final PropertyDescriptor property) {

        ChildrenCreation creation = null;

        if (property.isRelationship() && property.relationship().type() == RelationshipDescriptor.Type.MANY_TO_ONE) {

            creation = property.relationship().inverseReads().creation();
        }
        return creation;
    }

    private static boolean sampleable(final EntityMetadata parent) {

        return parent.adapterPlan().hasJpaOutput() && !RequiredParents.apply(parent);
    }

    private static ChildrenCreationSamples samples(final EntityMetadata child, final EntityMetadata parent) {

        final Optional<String> required = RequiredOnCreateAccessMethods.requiredCreateField(child);
        final String invalid = required.map(field -> FtRequestBodyEmitter.bodyObjectWithout(child, field)).orElse(null);

        return new ChildrenCreationSamples(FtRequestBodyEmitter.bodyObject(parent, false),
            FtRequestBodyEmitter.bodyObject(child, false), invalid, required.orElse(null));
    }

    private static boolean hasOtherRequiredParent(final EntityMetadata child, final PropertyDescriptor link) {

        return RequiredParents.of(child).stream().anyMatch(other -> !other.fieldName().equals(link.fieldName()));
    }

    /**
     * Returns the suites to mix in.
     *
     * @param  plan the resolved plan, or {@code null}
     * @return      the suite interfaces, none without a plan
     */
    static List<ClassName> interfaces(final @Nullable ChildrenCreationPlan plan) {

        if (plan == null) {

            return List.of();
        }

        if (plan.samples().invalidChildJson() == null) {

            return List.of(SpringTestClassNames.FT_CREATE_WITH_CHILDREN_TEST);
        }
        return List.of(SpringTestClassNames.FT_CREATE_WITH_CHILDREN_TEST,
            SpringTestClassNames.FT_CREATE_WITH_CHILDREN_REFUSED_TEST);
    }

    /**
     * Adds the hooks the suites run through.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the child entity metadata
     * @param plan        the resolved plan, or {@code null}
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final @Nullable ChildrenCreationPlan plan) {

        if (plan == null) {

            return;
        }
        typeBuilder.addMethod(pathMethod("createWithChildrenPath", plan.parentRestPath() + '/' + plan.segment()));
        typeBuilder.addMethod(pathMethod("createWithChildrenParentBasePath", plan.parentRestPath()));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("createWithChildrenParentField", plan.parentField()));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("createWithChildrenCollection", plan.collection()));
        typeBuilder
            .addMethod(FtOverrideMethods.stringReturn("createWithChildrenParentJson", plan.samples().parentJson()));
        typeBuilder
            .addMethod(FtOverrideMethods.stringReturn("createWithChildrenChildJson", plan.samples().childJson()));
        typeBuilder.addMethod(rowCount("createWithChildrenParentRows", plan.parentEntity()));
        typeBuilder.addMethod(rowCount("createWithChildrenChildRows", metadata.entityTypeName()));

        final String invalidJson = plan.samples().invalidChildJson();
        final String invalidField = plan.samples().invalidChildField();

        if (invalidJson != null && invalidField != null) {

            typeBuilder.addMethod(FtOverrideMethods.stringReturn("createWithChildrenInvalidChildJson", invalidJson));
            typeBuilder.addMethod(FtOverrideMethods.stringReturn("createWithChildrenInvalidChildField", invalidField));
        }
    }

    private static MethodSpec pathMethod(final String name, final String sibling) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $L", CodeBlock.of(SIBLING_PATH, sibling))
            .build();
    }

    private static MethodSpec rowCount(final String name, final ClassName entity) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(long.class)
            .beginControlFlow("try (var em = emf.createEntityManager())")
            .addStatement("return em.createQuery($S, Long.class).getSingleResult()",
                String.format(COUNT_ROWS, entity.simpleName()))
            .endControlFlow()
            .build();
    }
}
