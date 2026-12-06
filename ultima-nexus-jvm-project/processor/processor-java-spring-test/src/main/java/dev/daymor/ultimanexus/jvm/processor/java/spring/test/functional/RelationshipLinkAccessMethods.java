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

import java.util.concurrent.atomic.AtomicInteger;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTRelationshipLinkTest} template-method overrides on
 * a generated {@code {Entity}FT} for an entity that owns a link-capable
 * {@code @ManyToMany} relationship.
 *
 * <p>
 * The generated {@code linkOwnerIdPath()} persists an owner row,
 * {@code linkTargetIdPath()} persists a target row through the related
 * entity's {@code TestDataBuilder}, and {@code linkRelationshipSegment()}
 * returns the relationship path segment. The mixin drives the whole
 * link / unlink / existence lifecycle over HTTP against those ids.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RelationshipLinkAccessMethods {

    /** The bulk seeder's loop-bound parameter name. */
    private static final String COUNT_PARAM = "count";

    /** The field naming the counter that keeps each seeded link target distinct. */
    private static final String LINK_TARGET_SEQUENCE = "linkTargetSequence";

    /** JavaPoet statement declaring the bulk seeder's accumulator. */
    private static final String DECLARE_IDS = "final $T<$T> ids = new $T<>()";

    /** The owner-seeding accessor's name. */
    private static final String LINK_OWNER_ID_PATH = "linkOwnerIdPath";

    /** The target-seeding accessor's name. */
    private static final String LINK_TARGET_ID_PATH = "linkTargetIdPath";

    /** The bulk target-seeding accessor's name. */
    private static final String LINK_TARGET_ID_PATHS = "linkTargetIdPaths";

    /** {@code java.util.List}, the bulk seeder's return element. */
    private static final String LIST_SIMPLE_NAME = "List";

    /** {@code java.util.ArrayList}, the bulk seeder's accumulator. */
    private static final String ARRAY_LIST_SIMPLE_NAME = "ArrayList";

    /** Suffix appended to the {@code TestDataBuilder} factory class. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    /** Codegen literal opening a bounded index-based for-loop. */
    private static final String INDEX_LOOP_OPEN = "for (int index = 0; index < count; index++)";

    /** Package holding {@code List} / {@code ArrayList}. */
    private static final String JAVA_UTIL = "java.util";

    /** The local variable holding a seeded row. */
    private static final String ROW_VARIABLE = "row";

    /** Statement returning the seeded row's id as text. */
    private static final String RETURN_ROW_ID = "return row.getId().toString()";

    /** Statement collecting the seeded row's id as text. */
    private static final String COLLECT_ROW_ID = "ids.add(row.getId().toString())";

    /** Statement returning the collected ids. */
    private static final String RETURN_IDS = "return ids";

    private RelationshipLinkAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the relationship-link suite should be mixed in:
     * the entity exposes a {@code @ManyToMany} relationship whose
     * generated codegen includes the link vocabulary, the paginated finder
     * and the count the suite reads a link back through.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata) {

        // The suite proves a link landed by reading the relationship's count and collection back, so a
        // relationship generating only the link vocabulary would be tested against endpoints it does not publish.
        return findLinkedApplies(metadata);
    }

    /**
     * Returns whether the relationship find-linked / count suite
     * should be mixed in: the entity owns a link-capable
     * {@code @ManyToMany} whose codegen also generates the paginated
     * finder and the count. The link vocabulary is required because
     * the suite seeds the links through the {@code PUT} link API.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the suite applies
     */
    static boolean findLinkedApplies(final EntityMetadata metadata) {

        final PropertyDescriptor link = linkRelationship(metadata);

        if (link == null) {

            return false;
        }
        final RelationshipCodegen codegen = link.relationship().codegen();
        return codegen.find() && codegen.count();
    }

    /**
     * Adds the relationship-link template-method overrides to the
     * builder when the suite applies; otherwise leaves the builder
     * untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param seed        how the linked rows are seeded
     */
    static void addAll(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final LinkSeedShape seed) {

        final PropertyDescriptor link = linkRelationship(metadata);

        if (link == null) {

            return;
        }
        final FtStoreSeeding.Store store = FtStoreSeeding.of(metadata, seed.tablesPackage());
        final RelationshipDescriptor relationship = link.relationship();
        final ClassName target = relationship.targetSourceType();

        final ClassName targetBuilder = ClassName.get(target.packageName(), target.simpleName() + BUILDER_SUFFIX);
        // Distinct per call, not constant: a test may seed several targets, one by one or in bulk, and the whole
        // class shares one application context, so a constant unique value collides with the row seeded before it.
        // A monotonic counter makes each call its own row without the caller having to thread an index it does not
        // have.
        typeBuilder.addField(FieldSpec
            .builder(ClassName.get(AtomicInteger.class), LINK_TARGET_SEQUENCE, Modifier.PRIVATE, Modifier.STATIC,
                Modifier.FINAL)
            .addJavadoc("Hands each seeded link target its own row index.\n")
            .initializer("new $T()", AtomicInteger.class)
            .build());
        final CodeBlock targetRow = SeedRows.entity(targetBuilder, target.simpleName(),
            CodeBlock.of("$N.getAndIncrement()", LINK_TARGET_SEQUENCE));

        if (seed.overHttp()) {

            // The owner's own base path and body are already resolved for the test. The target has
            // its own of both: the same path prefix with its collection segment, and the row its
            // generated test-data builder produces, sent without the identifier and the members the application
            // assigns: the entity is not the wire type of an entity served through a request type of its own.
            typeBuilder.addMethod(httpSeedRowMethod(LINK_OWNER_ID_PATH, CodeBlock.of("getBasePath()"),
                CodeBlock.of("getValidInputJson()")));
            final CodeBlock targetPath = CodeBlock.of("getBasePath().substring(0, getBasePath().lastIndexOf('/')) + $S",
                relationship.targetRestPath());
            typeBuilder.addMethod(httpSeedRowMethod(LINK_TARGET_ID_PATH, targetPath, seededBody(targetRow)));
        } else {

            typeBuilder.addMethod(seedRowMethod(LINK_OWNER_ID_PATH, store, FtStoreSeeding.Row.of(metadata,
                sample(metadata.entityTypeName().packageName(), metadata.entitySimpleName()))));
            typeBuilder.addMethod(
                seedRowMethod(LINK_TARGET_ID_PATH, store, FtStoreSeeding.Row.target(relationship, targetRow)));
        }
        typeBuilder.addMethod(relationshipSegmentMethod(relationship.targetRestPath().substring(1)));

        if (relationship.codegen().find() && relationship.codegen().count()) {

            typeBuilder.addMethod(bulkSeedMethod(seed, store, FtStoreSeeding.Row.target(relationship, targetRow)));
        }
    }

    /**
     * Returns the create body of a row a test seeds over HTTP: the members of the row its test-data builder produces
     * that hold a value, without the identifier.
     *
     * {@snippet :
     *
     * CodeBlock body = RelationshipLinkAccessMethods.seededBody(CodeBlock.of("WinchTestDataBuilder.aWinch()"));
     * }
     *
     * @param  row the expression of the row.
     * @return     the body expression.
     */
    static CodeBlock seededBody(final CodeBlock row) {

        return CodeBlock.of("$T.of($L)", SpringTestClassNames.HTTP_SEEDED_BODIES, row);
    }

    /**
     * Returns a seeding method that POSTs a row to the application and
     * reads back the id it assigned.
     *
     * <p>
     * A reactive entity has neither an entity manager nor a blocking
     * repository, so its store is reachable only through the running
     * application. The row is created through the same endpoint a client
     * would use, which also keeps the seed honest — it exercises the write
     * path rather than going behind it.
     * </p>
     *
     * @param  name     the accessor name the functional test calls.
     * @param  basePath the expression yielding the REST path the row is
     *                  created at.
     * @param  body     the expression yielding the request body.
     * @return          the seeding method.
     */
    static MethodSpec httpSeedRowMethod(final String name, final CodeBlock basePath, final CodeBlock body) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(
                "final $T body = requestClient().post().uri($L).contentType($T.APPLICATION_JSON)"
                    + ".body($L).exchange().expectStatus().is2xxSuccessful().expectBody()"
                    + ".returnResult().getResponseBodyContent()",
                ArrayTypeName.of(TypeName.BYTE), basePath, SpringTestClassNames.MEDIA_TYPE, body)
            .addStatement("return $T.readIdPath(body)", SpringTestClassNames.HTTP_SEEDED_IDS)
            .build();
    }

    /**
     * Returns a seeding method that writes one row straight into the store and returns its id as text.
     *
     * @param  name  the accessor name the functional test calls.
     * @param  store the store the row is written into.
     * @param  row   the row.
     * @return       the seeding method.
     */
    static MethodSpec seedRowMethod(final String name, final FtStoreSeeding.Store store, final FtStoreSeeding.Row row) {

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder(name).addModifiers(Modifier.PUBLIC).returns(String.class);
        FtStoreSeeding.storeAs(method, store, ROW_VARIABLE, row);
        return method.addStatement(RETURN_ROW_ID).build();
    }

    private static CodeBlock sample(final String packageName, final String simpleName) {

        return CodeBlock.of("$T.a$L()", ClassName.get(packageName, simpleName + BUILDER_SUFFIX), simpleName);
    }

    /**
     * Returns the bulk seeding method for the way this stack reaches its
     * store.
     *
     * @param  seed  how the linked rows are seeded.
     * @param  store the store the rows are written into.
     * @param  row   the target row each iteration writes.
     * @return       the bulk seeding method.
     */
    private static MethodSpec bulkSeedMethod(
        final LinkSeedShape seed, final FtStoreSeeding.Store store, final FtStoreSeeding.Row row) {

        if (seed.overHttp()) {

            return httpSeedRowsMethod();
        }
        return seedRowsMethod(store, row);
    }

    /**
     * Returns the bulk seeding method, which POSTs the target rows through
     * the application and collects the ids it assigned.
     *
     * @return the bulk seeding method.
     */
    private static MethodSpec httpSeedRowsMethod() {

        final ClassName listType = ClassName.get(JAVA_UTIL, LIST_SIMPLE_NAME);
        final ClassName arrayListType = ClassName.get(JAVA_UTIL, ARRAY_LIST_SIMPLE_NAME);
        return MethodSpec.methodBuilder(LINK_TARGET_ID_PATHS)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(listType, ClassName.get(String.class)))
            .addParameter(int.class, COUNT_PARAM, Modifier.FINAL)
            .addStatement(DECLARE_IDS, listType, String.class, arrayListType)
            .beginControlFlow(INDEX_LOOP_OPEN)
            .addStatement("ids.add(linkTargetIdPath())")
            .endControlFlow()
            .addStatement(RETURN_IDS)
            .build();
    }

    private static MethodSpec seedRowsMethod(final FtStoreSeeding.Store store, final FtStoreSeeding.Row row) {

        final ClassName listType = ClassName.get(JAVA_UTIL, LIST_SIMPLE_NAME);
        final ClassName arrayListType = ClassName.get(JAVA_UTIL, ARRAY_LIST_SIMPLE_NAME);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(LINK_TARGET_ID_PATHS)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(listType, ClassName.get(String.class)))
            .addParameter(int.class, COUNT_PARAM, Modifier.FINAL)
            .addStatement(DECLARE_IDS, listType, String.class, arrayListType)
            .beginControlFlow(INDEX_LOOP_OPEN);
        FtStoreSeeding.storeAs(method, store, ROW_VARIABLE, row);
        return method.addStatement(COLLECT_ROW_ID).endControlFlow().addStatement(RETURN_IDS).build();
    }

    private static MethodSpec relationshipSegmentMethod(final String segment) {

        return MethodSpec.methodBuilder("linkRelationshipSegment")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", segment)
            .build();
    }

    static @Nullable PropertyDescriptor linkRelationship(final EntityMetadata metadata) {

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            // Only a many-to-many gets the PUT/DELETE link sub-resource. `LINK` on a singular
            // relationship declares intent the generator does not fulfil, so selecting it here
            // produces a suite that exercises endpoints the application never publishes.
            if (relationship != null
                && relationship.codegen().link()
                && relationship.type() == RelationshipDescriptor.Type.MANY_TO_MANY) {

                return property;
            }
        }
        return null;
    }
}
