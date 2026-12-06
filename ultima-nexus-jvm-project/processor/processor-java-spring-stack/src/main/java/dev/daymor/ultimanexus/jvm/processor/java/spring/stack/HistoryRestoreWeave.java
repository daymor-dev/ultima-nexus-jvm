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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.annotation.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Adds the restore route to an entity's generated history controller.
 *
 * <p>
 * A restore puts an entity back to a recorded revision through the entity's own read and replace, so the history
 * controller is given the entity's controller and the framework's restore request builder, and names what the
 * restore may put back. It is woven in only where the entity can be read and replaced over REST: a trail of an entity
 * with no replace route has nothing to restore through.
 * </p>
 *
 * <p>
 * The restorable fields are the entity's own scalar and embedded values. The identifier, the version and the owner
 * stay as the entity holds them now, a relationship keeps its current target (the trail does not record it as an
 * identifier the
 * request accepts), and a field under a field restriction is withheld so it keeps its stored value.
 * </p>
 *
 * {@snippet :
 * HistoryRestoreWeave restore = new HistoryRestoreWeave(metadata, HistoryStrategy.SNAPSHOT);
 *
 * if (restore.applies()) {
 *
 *     restore.weaveMembers(builder, false);
 *     restore.weaveConstructor(constructor);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryControllerClassGenerator
 * @see    ReactiveHistoryControllerClassGenerator
 * @since  0.9.0
 */
final class HistoryRestoreWeave {

    /** The field holding the entity's own controller. */
    static final String ENTITY_CONTROLLER_FIELD = "entityController";

    /** The field holding the restore request builder. */
    static final String RESTORE_REQUESTS_FIELD = "historyRestoreRequests";

    /** The identifier property every entity carries. */
    private static final String ID = "id";

    /** The version property a versioned entity carries. */
    private static final String VERSION = "version";

    /** The statement assigning a constructor parameter to its field. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** The statement returning a field. */
    private static final String RETURN_FIELD = "return $N";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** What each revision of the entity records. */
    private final HistoryStrategy strategy;

    /**
     * Creates the weave.
     *
     * @param metadata the entity metadata.
     * @param strategy what each revision of the entity records.
     */
    HistoryRestoreWeave(final EntityMetadata metadata, final HistoryStrategy strategy) {

        this.metadata = metadata;
        this.strategy = strategy;
    }

    /**
     * Returns whether the entity can be restored over REST: it is read and replaced by identifier there, on the
     * servlet or the reactive stack — the history controller follows whichever REST controller the entity has.
     *
     * @return {@code true} when the restore route is generated.
     */
    boolean applies() {

        final AdapterPlan plan = metadata.adapterPlan();
        return (plan.hasRestInput() || plan.hasReactiveRestInput())
            && metadata.operations().hasFindById()
            && metadata.operations().hasUpdateById();
    }

    /**
     * Returns the history interface the controller implements: the restoring one.
     *
     * @param  reactive whether the controller is the reactive one.
     * @return          the parameterized restore interface.
     */
    TypeName superinterface(final boolean reactive) {

        final ClassName raw;

        if (reactive) {

            raw = HistoryStackClassNames.REACTIVE_HISTORY_RESTORE;
        } else {

            raw = HistoryStackClassNames.MVC_HISTORY_RESTORE;
        }
        return ParameterizedTypeName.get(raw, metadata.boxedIdType(), DomainTypes.requestOf(metadata));
    }

    /**
     * Adds the collaborator fields and the restore hooks to the controller.
     *
     * @param builder  the controller being generated.
     * @param reactive whether the controller is the reactive one.
     */
    void weaveMembers(final TypeSpec.Builder builder, final boolean reactive) {

        builder
            .addField(FieldSpec.builder(entityController(), ENTITY_CONTROLLER_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build())
            .addField(
                FieldSpec
                    .builder(HistoryStackClassNames.HISTORY_RESTORE_REQUESTS, RESTORE_REQUESTS_FIELD, Modifier.PRIVATE,
                        Modifier.FINAL)
                    .build())
            .addMethod(historyStrategy())
            .addMethod(accessor("getHistoryRestoreRequests", HistoryStackClassNames.HISTORY_RESTORE_REQUESTS,
                RESTORE_REQUESTS_FIELD))
            .addMethod(accessor("restoreReader", readerType(reactive), ENTITY_CONTROLLER_FIELD))
            .addMethod(accessor("restoreWriter", writerType(reactive), ENTITY_CONTROLLER_FIELD))
            .addMethod(restoreIdentifier())
            .addMethod(fieldSet("restorableFields", restorableFields()))
            .addMethod(fieldSet("withheldFields", withheldFields()))
            .addMethod(restoreRequestType());
    }

    /**
     * Injects the entity's controller and the restore request builder through the controller's constructor.
     *
     * @param constructor the controller's constructor being generated.
     */
    void weaveConstructor(final MethodSpec.Builder constructor) {

        constructor
            .addParameter(
                ParameterSpec.builder(entityController(), ENTITY_CONTROLLER_FIELD).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(HistoryStackClassNames.HISTORY_RESTORE_REQUESTS, RESTORE_REQUESTS_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement(ASSIGN_FIELD, ENTITY_CONTROLLER_FIELD, ENTITY_CONTROLLER_FIELD)
            .addStatement(ASSIGN_FIELD, RESTORE_REQUESTS_FIELD, RESTORE_REQUESTS_FIELD);
    }

    private ClassName entityController() {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + "Controller");
    }

    /**
     * Returns the request fields a revision may put back.
     *
     * @return the restorable field names, in declaration order.
     */
    List<String> restorableFields() {

        final Set<String> withheld = new LinkedHashSet<>(withheldFields());
        final List<String> restorable = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            final String name = property.fieldName();

            if (property.relationship() == null
                && !withheld.contains(name)
                && !ID.equals(name)
                && !(metadata.versioned() && VERSION.equals(name))
                && !name.equals(ownerField())) {

                restorable.add(name);
            }
        }
        return Collections.unmodifiableList(restorable);
    }

    /**
     * Returns the request fields a restore leaves out so they keep their stored value.
     *
     * @return the withheld field names, in declaration order.
     */
    List<String> withheldFields() {

        final SecurityConfig security = metadata.dtoContext().securityConfig();

        if (!security.enabled()) {

            return List.of();
        }
        return List.copyOf(security.restrictedFields().keySet());
    }

    // A restore never moves a row to another owner: the owner it was recorded with may no longer be the one who
    // holds it, and handing it back would be a transfer nobody asked for.
    private String ownerField() {

        if (!metadata.owned()) {

            return "";
        }
        final String path = metadata.ownership().ownerPath();
        final int dot = path.indexOf('.');

        if (dot < 0) {

            return path;
        }
        return path.substring(0, dot);
    }

    private TypeName readerType(final boolean reactive) {

        final WildcardTypeName any = WildcardTypeName.subtypeOf(Object.class);

        if (reactive) {

            return ParameterizedTypeName.get(HistoryStackClassNames.REACTIVE_FIND_BY_ID, metadata.boxedIdType(), any,
                any);
        }
        return ParameterizedTypeName.get(HistoryStackClassNames.MVC_FIND_BY_ID, metadata.boxedIdType(), any, any);
    }

    private TypeName writerType(final boolean reactive) {

        final WildcardTypeName any = WildcardTypeName.subtypeOf(Object.class);
        final ClassName request = DomainTypes.requestOf(metadata);

        if (reactive) {

            return ParameterizedTypeName.get(HistoryStackClassNames.REACTIVE_UPDATE_BY_ID, metadata.boxedIdType(),
                request, any, any);
        }
        return ParameterizedTypeName.get(HistoryStackClassNames.MVC_UPDATE_BY_ID, metadata.boxedIdType(), any, request,
            any);
    }

    private MethodSpec historyStrategy() {

        return MethodSpec.methodBuilder("historyStrategy")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(HistoryStackClassNames.HISTORY_STRATEGY)
            .addStatement("return $T.$L", HistoryStackClassNames.HISTORY_STRATEGY, strategy.name())
            .build();
    }

    private MethodSpec restoreIdentifier() {

        return MethodSpec.methodBuilder("restoreIdentifier")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(metadata.boxedIdType())
            .addParameter(ParameterSpec.builder(String.class, ID).addModifiers(Modifier.FINAL).build())
            .addStatement("return $L", new HistoryOwnershipGate(metadata).identifier())
            .build();
    }

    private MethodSpec restoreRequestType() {

        final ClassName request = DomainTypes.requestOf(metadata);
        return MethodSpec.methodBuilder("restoreRequestType")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Class.class), request))
            .addStatement("return $T.class", request)
            .build();
    }

    private static MethodSpec accessor(final String name, final TypeName type, final String field) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(type)
            .addStatement(RETURN_FIELD, field)
            .build();
    }

    private static MethodSpec fieldSet(final String name, final List<String> fields) {

        final CodeBlock.Builder literal = CodeBlock.builder().add("return $T.of(", Set.class);

        for (int index = 0; index < fields.size(); index++) {

            if (index > 0) {

                literal.add(", ");
            }
            literal.add("$S", fields.get(index));
        }
        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(Set.class, String.class))
            .addStatement(literal.add(")").build())
            .build();
    }
}
