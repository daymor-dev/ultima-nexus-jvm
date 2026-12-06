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

package dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generates the {@code {Entity}TransitionsController} {@code @RestController}
 * exposing {@code GET /{path}/{id}/transitions} — the events legal from an
 * entity's current state.
 *
 * <p>
 * The endpoint loads the entity through the framework's find-by-id input
 * port (so a missing id yields the framework's standard {@code 404}),
 * reads its current state, and returns the legal events from the shared
 * {@code {Entity}Transitions} table. It is a read-only advertisement of the
 * lifecycle — clients drive an actual transition by posting the event to its
 * sub-resource, never by reading this list. Keeping the endpoint in its own
 * controller leaves the main CRUD controller untouched and lets the
 * transitions surface be emitted purely from the state-machine descriptor.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new TransitionsControllerGenerator(metadata, "proc.Name").generate();
 *
 * // Produces:
 * // @RestController
 * // @RequestMapping("/orders")
 * // public class OrderTransitionsController {
 * //     // constructor injects InputPortFindById<UUID, OrderModel> and OrderTransitions
 * //     @GetMapping("/{id}/transitions")
 * //     public ResponseEntity<Set<String>> transitions(@PathVariable UUID id) {
 * //         return ResponseEntity.ok(transitions.legalEvents(findById.findById(id).getStatus()));
 * //     }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    TransitionTableGenerator
 * @since  0.9.0
 */
public final class TransitionsControllerGenerator {

    /** Suffix of the generated transitions controller. */
    private static final String SUFFIX = "TransitionsController";

    /** The injected find-by-id input-port field name. */
    private static final String FIND_BY_ID_FIELD = "findByIdPort";

    /** The id path-variable name. */
    private static final String ID_PARAM = "id";

    /** Constructor-body assignment template. */
    private static final String ASSIGN = "this.$N = $N";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Entity metadata supplying names, id type, state machine, and REST path. */
    private final EntityMetadata metadata;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** The resolved naming helper. */
    private final StateMachineNaming naming;

    /** The injected transition-table bean field name. */
    private final String transitionsField;

    /**
     * Creates a generator for the entity's transitions controller.
     *
     * @param entityMetadata the entity metadata; its
     *                       {@link EntityMetadata#hasStateMachine()} must be
     *                       {@code true}.
     * @param processor      the canonical processor name written to
     *                       {@code @Generated}.
     */
    public TransitionsControllerGenerator(final EntityMetadata entityMetadata, final String processor) {

        this.metadata = entityMetadata;
        this.processorName = processor;
        this.naming = new StateMachineNaming(entityMetadata);
        this.transitionsField = NamingConventions.decapitalize(naming.transitionsType().simpleName());
    }

    /**
     * Generates the transitions controller class.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName modelType = DomainTypes.domainOf(metadata);
        final TypeName idType = metadata.boxedIdType();
        final ParameterizedTypeName findByIdType
            = ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_FIND_BY_ID, idType, modelType);
        final List<TransitionDescriptor> typeTransitions = methodlessTransitions();

        final TypeSpec.Builder builder = TypeSpec.classBuilder(metadata.entitySimpleName() + SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(requestMapping())
            .addAnnotation(generatedAnnotation())
            .addField(FieldSpec.builder(findByIdType, FIND_BY_ID_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(naming.transitionsType(), transitionsField, Modifier.PRIVATE, Modifier.FINAL)
                .build());

        for (final TransitionDescriptor transition: typeTransitions) {

            builder.addField(
                FieldSpec
                    .builder(TypeTransitionUseCaseGenerator.useCaseType(metadata, transition), useCaseField(transition),
                        Modifier.PRIVATE, Modifier.FINAL)
                    .build());
        }
        builder.addMethod(constructor(findByIdType, typeTransitions)).addMethod(transitionsEndpoint(idType));

        for (final TransitionDescriptor transition: typeTransitions) {

            builder.addMethod(driveEndpoint(transition, idType));
        }

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private List<TransitionDescriptor> methodlessTransitions() {

        final List<TransitionDescriptor> result = new ArrayList<>();

        for (final TransitionDescriptor transition: metadata.stateMachine().publicTransitions()) {

            if (!transition.hasMethod()) {

                result.add(transition);
            }
        }
        return result;
    }

    private static String useCaseField(final TransitionDescriptor transition) {

        return NamingConventions.decapitalize(transition.event()) + "UseCase";
    }

    private MethodSpec constructor(
        final ParameterizedTypeName findByIdType, final List<TransitionDescriptor> typeTransitions) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(findByIdType, FIND_BY_ID_FIELD).addModifiers(Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(naming.transitionsType(), transitionsField).addModifiers(Modifier.FINAL).build());

        for (final TransitionDescriptor transition: typeTransitions) {

            constructor.addParameter(ParameterSpec
                .builder(TypeTransitionUseCaseGenerator.useCaseType(metadata, transition), useCaseField(transition))
                .addModifiers(Modifier.FINAL)
                .build());
        }
        constructor.addStatement(ASSIGN, FIND_BY_ID_FIELD, FIND_BY_ID_FIELD)
            .addStatement(ASSIGN, transitionsField, transitionsField);

        for (final TransitionDescriptor transition: typeTransitions) {

            constructor.addStatement(ASSIGN, useCaseField(transition), useCaseField(transition));
        }
        return constructor.build();
    }

    private MethodSpec driveEndpoint(final TransitionDescriptor transition, final TypeName idType) {

        final ClassName modelType = DomainTypes.domainOf(metadata);
        final ClassName commandType = TypeTransitionUseCaseGenerator.commandType(metadata, transition);
        return MethodSpec.methodBuilder(transition.event())
            .addAnnotation(AnnotationSpec.builder(StateMachineClassNames.POST_MAPPING)
                .addMember(VALUE, "$S", "/{id}/" + NamingConventions.toKebabCase(transition.event()))
                .build())
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, modelType))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM)
                .addAnnotation(StateMachineClassNames.PATH_VARIABLE)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("return $T.ok($N.invoke(new $T($N)))", SpringClassNames.RESPONSE_ENTITY,
                useCaseField(transition), commandType, ID_PARAM)
            .build();
    }

    private MethodSpec transitionsEndpoint(final TypeName idType) {

        final TypeName stateType = stateType();
        final String stateGetter = GetterNames.toGetterName(metadata.stateMachine().stateField(), stateType);
        final ParameterizedTypeName responseType = ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY,
            ParameterizedTypeName.get(StateMachineClassNames.SET, StateMachineClassNames.STRING));
        return MethodSpec.methodBuilder("transitions")
            .addAnnotation(AnnotationSpec.builder(StateMachineClassNames.GET_MAPPING)
                .addMember(VALUE, "$S", "/{id}/transitions")
                .build())
            .addModifiers(Modifier.PUBLIC)
            .returns(responseType)
            .addParameter(ParameterSpec.builder(idType, ID_PARAM)
                .addAnnotation(StateMachineClassNames.PATH_VARIABLE)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("return $T.ok($N.legalEvents($N.findById($N).$L()))", SpringClassNames.RESPONSE_ENTITY,
                transitionsField, FIND_BY_ID_FIELD, ID_PARAM, stateGetter)
            .build();
    }

    private AnnotationSpec requestMapping() {

        return AnnotationSpec.builder(SpringClassNames.REQUEST_MAPPING)
            .addMember(VALUE, "$S", metadata.restPath())
            .build();
    }

    private TypeName stateType() {

        final TypeName stateEnum = metadata.stateMachine().stateEnumType();

        if (stateEnum == null) {

            return TypeName.OBJECT;
        }
        return stateEnum;
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
