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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SubResourceEndpoints;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Decides which suites cover the rows an entity serves under another entity's
 * path, and emits the hooks they seed through.
 *
 * <p>
 * Two shapes are covered. A child's rows under its parent —
 * {@code /shelves/{shelfId}/books} — owed by the child's {@code SUB_RESOURCE}
 * or by a read the parent declared on its inverse collection. And the owners a
 * many-to-many target is linked to — {@code /tags/{tagId}/tracks} — owed by a
 * read the target declared on its inverse side. Which endpoints exist is the
 * same {@link SubResourceEndpoints} answer the controllers were generated from,
 * so a suite is mixed in exactly when its endpoint was generated.
 * </p>
 *
 * <p>
 * The children listing asserts the framework's plain page shape, so it is left
 * out where the entity answers with a hypermedia or cursor page instead, like
 * the other raw-page suites. The owners listing is served by the owner's input
 * adapter, which answers the plain page whatever shape the entity's own
 * collection has, so only a cursor page — which carries no total — leaves it
 * out.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SubResourceAccessMethods {

    /** The counter keeping each seeded parent distinct across the class's shared context. */
    private static final String PARENT_SEQUENCE = "subResourceParentSequence";

    /** The parent-seeding hook's name. */
    private static final String PARENT_ID_PATH = "subResourceParentIdPath";

    /** Suffix appended to the {@code TestDataBuilder} factory class. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    /** The expression resolving a sibling collection's path from the tested entity's. */
    private static final String SIBLING_PATH = "getBasePath().substring(0, getBasePath().lastIndexOf('/')) + $S";

    private SubResourceAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns the suites to mix in for the rows this entity serves under
     * another entity's path.
     *
     * @param  metadata    the entity metadata
     * @param  flags       the entity's controller surface
     * @param  queryConfig the entity's query configuration
     * @return             the suite interfaces, in a stable order
     */
    static List<ClassName> interfaces(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig) {

        final SubResourceEndpoints owners = inverseLinkEndpoints(metadata, flags, queryConfig);
        final List<ClassName> suites = childSuites(metadata, flags, queryConfig);

        addIf(suites, owners.list() && !flags.reads().hasCursorPagination(),
            SpringTestClassNames.FT_INVERSE_LINK_LIST_TEST);
        addIf(suites, owners.count(), SpringTestClassNames.FT_INVERSE_LINK_COUNT_TEST);
        return suites;
    }

    /**
     * Returns the suites for the entity's own rows served under its parent's
     * path.
     *
     * <p>
     * A child can be filed under a parent through its own create only when its
     * body carries the parent; otherwise only the create under the parent's
     * path can, and without it no child can be seeded to list or count. A create
     * is checked by reading the child back when that shows the parent, and
     * through the listing under the parent otherwise.
     * </p>
     *
     * @param  metadata    the entity metadata
     * @param  flags       the entity's controller surface
     * @param  queryConfig the entity's query configuration
     * @return             the suite interfaces, in a stable order
     */
    private static List<ClassName> childSuites(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig) {

        final SubResourceEndpoints children = endpoints(metadata, flags, queryConfig);
        final boolean parentShown = parentShownOnRead(metadata, flags, queryConfig);
        final boolean seedable = parentShown || children.create();
        final boolean listed = children.list() && plainPage(flags) && seedable;
        final List<ClassName> suites = new ArrayList<>();

        addIf(suites, listed, SpringTestClassNames.FT_SUB_RESOURCE_LIST_TEST);
        addIf(suites, children.count() && seedable, SpringTestClassNames.FT_SUB_RESOURCE_COUNT_TEST);
        addIf(suites, children.create() && parentShown, SpringTestClassNames.FT_SUB_RESOURCE_CREATE_TEST);
        addIf(suites, children.create() && !parentShown && listed,
            SpringTestClassNames.FT_SUB_RESOURCE_CREATE_LISTED_TEST);
        addIf(suites, children.create() && metadata.adapterPlan().hasJpaOutput(),
            SpringTestClassNames.FT_SUB_RESOURCE_MISSING_PARENT_TEST);
        suites.addAll(
            ToOneReferenceAccessMethods.suites(metadata, flags, parentReference(metadata, flags, queryConfig) != null));
        return suites;
    }

    /**
     * Returns whether reading the child back shows the parent it was filed
     * under.
     *
     * <p>
     * An entity served as-is on a JPA store renders a lazily loaded parent as an
     * id reference without loading it. A store whose row leaves the parent out of
     * its JSON renders nothing, so the created child can only be traced to its
     * parent through the listing under it.
     * </p>
     *
     * @param  metadata    the entity metadata
     * @param  flags       the entity's controller surface
     * @param  queryConfig the entity's query configuration
     * @return             whether the child's own representation carries the
     *                     parent
     */
    private static boolean parentShownOnRead(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig) {

        final PropertyDescriptor parent = parentReference(metadata, flags, queryConfig);
        final boolean servedAsEntity
            = metadata.adapterPlan().carriesGeneratedEntityEndToEnd() || metadata.naming().dtoTypology().isSame();
        return parent == null
            || !servedAsEntity
            || !parent.relationship().isLazy()
            || metadata.adapterPlan().hasJpaOutput();
    }

    private static void addIf(final List<ClassName> sink, final boolean condition, final ClassName suite) {

        if (condition) {

            sink.add(suite);
        }
    }

    /**
     * Returns the endpoints the entity serves under its parent's path.
     *
     * @param  metadata    the entity metadata
     * @param  flags       the entity's controller surface
     * @param  queryConfig the entity's query configuration
     * @return             the endpoints, none when it serves nothing there
     */
    static SubResourceEndpoints endpoints(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig) {

        final PropertyDescriptor parent = parentReference(metadata, flags, queryConfig);

        if (parent == null) {

            return new SubResourceEndpoints(false, false, false);
        }
        return toParent(metadata, flags, queryConfig, parent.relationship());
    }

    /**
     * Returns the endpoints the entity serves under a linked target's path.
     *
     * @param  metadata    the entity metadata
     * @param  flags       the entity's controller surface
     * @param  queryConfig the entity's query configuration
     * @return             the endpoints, none when it serves nothing there
     */
    static SubResourceEndpoints inverseLinkEndpoints(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig) {

        final PropertyDescriptor link = RelationshipLinkAccessMethods.linkRelationship(metadata);

        if (link == null) {

            return new SubResourceEndpoints(false, false, false);
        }
        return SubResourceEndpoints.forInverseLink(link.relationship(), QuerySurfaces.of(metadata, queryConfig),
            flags.reads().hasFindAll());
    }

    /**
     * Returns whether a listing suite's page shape is the one this entity
     * answers with.
     *
     * @param  flags the entity's controller surface
     * @return       whether the plain page shape applies
     */
    static boolean plainPage(final ControllerSurfaceFlags flags) {

        return !flags.reads().hasCursorPagination() && !flags.behaviour().isHateoasEnabled();
    }

    /**
     * Adds the hooks the sub-resource suites seed through, when any applies.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the entity's controller surface
     * @param queryConfig the entity's query configuration
     * @param seed        how rows are seeded on this stack
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final QueryConfig queryConfig, final LinkSeedShape seed) {

        final PropertyDescriptor parent = parentReference(metadata, flags, queryConfig);

        if (parent == null) {

            return;
        }
        final ClassName parentSource = parent.relationship().targetSourceType();
        // The test-data builder sits beside the parent's persistence entity, which a topology with a generated
        // DTO keeps in a package of its own, not beside the declaration.
        final String builderPackage = parent.relationship().targetEntityType().packageName();
        final CodeBlock parentPath = CodeBlock.of(SIBLING_PATH, parent.relationship().targetRestPath());

        typeBuilder.addMethod(MethodSpec.methodBuilder("subResourceParentBasePath")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $L", parentPath)
            .build());
        typeBuilder.addMethod(MethodSpec.methodBuilder("subResourceParentField")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", parent.fieldName())
            .build());

        if (!parentShownOnRead(metadata, flags, queryConfig) && endpoints(metadata, flags, queryConfig).create()) {

            typeBuilder.addMethod(MethodSpec.methodBuilder("seedsUnderParentPath")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(boolean.class)
                .addStatement("return true")
                .build());
        }

        ToOneReferenceAccessMethods.addPatchGates(typeBuilder, metadata, flags, true);

        final ClassName builder = ClassName.get(builderPackage, parentSource.simpleName() + BUILDER_SUFFIX);
        // Distinct per call, on every store: every scenario seeds fresh parents in one shared context.
        typeBuilder.addField(FieldSpec
            .builder(ClassName.get(AtomicInteger.class), PARENT_SEQUENCE, Modifier.PRIVATE, Modifier.STATIC,
                Modifier.FINAL)
            .addJavadoc("Hands each seeded parent its own row index.\n")
            .initializer("new $T()", AtomicInteger.class)
            .build());
        final CodeBlock parentRow = SeedRows.entity(builder, parentSource.simpleName(),
            CodeBlock.of("$N.getAndIncrement()", PARENT_SEQUENCE));

        if (seed.overHttp()) {

            typeBuilder.addMethod(RelationshipLinkAccessMethods.httpSeedRowMethod(PARENT_ID_PATH, parentPath,
                RelationshipLinkAccessMethods.seededBody(parentRow)));
        } else {

            typeBuilder.addMethod(RelationshipLinkAccessMethods.seedRowMethod(PARENT_ID_PATH,
                FtStoreSeeding.of(metadata, seed.tablesPackage()),
                FtStoreSeeding.Row.target(parent.relationship(), parentRow)));
        }
    }

    /**
     * Adds the hook the inverse-link suites resolve the target's path through,
     * when any applies.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the entity's controller surface
     * @param queryConfig the entity's query configuration
     */
    static void addInverseLink(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final QueryConfig queryConfig) {

        if (!inverseLinkEndpoints(metadata, flags, queryConfig).any()) {

            return;
        }
        final PropertyDescriptor link = RelationshipLinkAccessMethods.linkRelationship(metadata);

        if (link == null) {

            return;
        }
        typeBuilder.addMethod(MethodSpec.methodBuilder("inverseLinkTargetBasePath")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return " + SIBLING_PATH, link.relationship().targetRestPath())
            .build());
    }

    // Children are seeded through the entity's own create endpoint, so a suite needs the entity to create.
    private static @Nullable PropertyDescriptor parentReference(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig) {

        if (!flags.writes().hasSave()) {

            return null;
        }

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship()
                && property.relationship().type() == RelationshipDescriptor.Type.MANY_TO_ONE
                && toParent(metadata, flags, queryConfig, property.relationship()).any()) {

                return property;
            }
        }
        return null;
    }

    private static SubResourceEndpoints toParent(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig,
        final RelationshipDescriptor relationship) {

        return SubResourceEndpoints.forToOne(relationship, QuerySurfaces.of(metadata, queryConfig),
            flags.reads().hasFindAll());
    }
}
