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

import java.util.List;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionCommandRecordGenerator;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Generates the {@code {Entity}{Event}UseCase} {@code @Service} for a pure
 * type-level transition — a {@code @Transition} declared on the entity type
 * itself with no backing business method.
 *
 * <p>
 * A method-backed transition rides the auto-discovered action use case
 * (whose body calls the user's method); a type-level transition has no such
 * method, so the framework performs the plain state change directly. The
 * generated use case implements the transport-neutral framework
 * {@code InputPortAction} over the entity's id-only transition command: it
 * loads the entity, enforces the lifecycle guard, rebuilds it with the state
 * field set to the transition's target, saves it, and runs the same post-save
 * effects (transition event, history audit) the method-backed path does.
 * Because it binds no transport, the same use case drives the transition over
 * REST and messaging exactly as a method-backed action does.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new TypeTransitionUseCaseGenerator(metadata, transition, "proc.Name").generate();
 *
 * // Produces (for a type-level @Transition from OPEN on "archive" to ARCHIVED):
 * // @Service @Transactional
 * // public class TicketArchiveUseCase implements the framework action port {
 * // public Ticket invoke(TicketArchiveCommand command) {
 * // Ticket entity = loadEntity(command.id());
 * // // guard: refuse when "archive" is not legal from the current state
 * // return getOutputPortSave().save(entity.toBuilder().status(Status.ARCHIVED).build());
 * // }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    TransitionGuardWeaver
 * @since  0.9.0
 */
public final class TypeTransitionUseCaseGenerator {

    /** Constructor-body assignment template. */
    private static final String ASSIGN = "this.$N = $N";

    /** The save-output-port accessor method name. */
    private static final String GET_OUTPUT_PORT_SAVE = "getOutputPortSave";

    /** The command parameter name. */
    private static final String COMMAND_PARAM = "command";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Port-accessor return statement template. */
    private static final String RETURN_FIELD = "return $N";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The type-level transition this use case drives. */
    private final TransitionDescriptor transition;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** The domain type the transition loads and persists. */
    private final ClassName domainType;

    /** The write-output-port field name. */
    private final String portField;

    /** The guard / effect weaver shared with the method-backed path. */
    private final TransitionGuardWeaver guardWeaver;

    /**
     * Creates a use-case generator for one type-level transition.
     *
     * @param entityMetadata the entity metadata.
     * @param transition     the methodless type-level transition.
     * @param processor      the canonical processor name.
     */
    public TypeTransitionUseCaseGenerator(
        final EntityMetadata entityMetadata, final TransitionDescriptor transition, final String processor) {

        this.metadata = entityMetadata;
        this.transition = transition;
        this.processorName = processor;
        this.domainType = DomainTypes.domainOf(entityMetadata);
        this.portField = NamingConventions.decapitalize(DomainTypes.writeOutputPortSimpleName(entityMetadata));
        this.guardWeaver = new TransitionGuardWeaver(entityMetadata, transition);
    }

    /**
     * Returns the generated use-case type for the transition —
     * {@code {Entity}{Event}UseCase}.
     *
     * @param  metadata   the entity metadata.
     * @param  transition the type-level transition.
     * @return            the use-case class name.
     */
    public static ClassName useCaseType(final EntityMetadata metadata, final TransitionDescriptor transition) {

        return ClassName.get(metadata.packageName(),
            metadata.entitySimpleName() + NamingConventions.capitalize(transition.event()) + "UseCase");
    }

    /**
     * Returns the id-only command type for the transition —
     * {@code {Entity}{Event}Command}.
     *
     * @param  metadata   the entity metadata.
     * @param  transition the type-level transition.
     * @return            the command class name.
     */
    public static ClassName commandType(final EntityMetadata metadata, final TransitionDescriptor transition) {

        return ClassName.get(metadata.packageName(),
            metadata.entitySimpleName() + NamingConventions.capitalize(transition.event()) + "Command");
    }

    /**
     * Writes the id-only command record for every pure type-level transition
     * of the entity.
     *
     * <p>
     * Each command carries only the target entity id; the generated
     * {@code {Entity}{Event}UseCase} loads, guards, and transitions it. The
     * record is synthesised through {@link ActionCommandRecordGenerator}
     * (the same generator the method-backed commands use) from a
     * {@link ActionShape#VOID} action so the id-only shape is shared. A no-op
     * when the entity declares no methodless transition.
     * </p>
     *
     * @param environment   the environment the records are written through.
     * @param origin        the declaration the records were generated from.
     * @param metadata      the entity metadata.
     * @param processorName the canonical processor name.
     */
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    public static void writeCommandRecords(
        final SourceEnvironment environment, final SourceElement origin, final EntityMetadata metadata,
        final String processorName) {

        if (!metadata.hasStateMachine()
            || !metadata.adapterPlan().hasAnyInput()
            || !(metadata.adapterPlan().hasJpaOutput()
                || metadata.adapterPlan().hasJdbcOutput()
                || metadata.adapterPlan().hasJooqOutput()
                || metadata.adapterPlan().hasR2dbcOutput())) {

            return;
        }

        for (final TransitionDescriptor transition: metadata.stateMachine().transitions()) {

            if (transition.hasMethod()) {

                continue;
            }
            final ActionEndpoint endpoint = new ActionEndpoint(NamingConventions.toKebabCase(transition.event()),
                "POST", "", List.of(), false, "", "");
            final ActionDescriptor synthetic
                = ActionDescriptor.of(transition.event(), ActionShape.VOID, List.of(), TypeName.VOID, endpoint);
            new ActionCommandRecordGenerator(metadata.packageName(), commandType(metadata, transition).simpleName(),
                metadata.boxedIdType(), synthetic, processorName).write(environment, origin);
        }
    }

    /**
     * Generates the type-level transition use-case bean.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName portType
            = ClassName.get(metadata.packageName(), DomainTypes.writeOutputPortSimpleName(metadata));
        final TypeSpec.Builder builder = TypeSpec.classBuilder(useCaseType(metadata, transition).simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.SERVICE)
            .addAnnotation(AnnotationSpec.builder(ActionClassNames.TRANSACTIONAL).build())
            .addAnnotation(generatedAnnotation())
            .addSuperinterface(ParameterizedTypeName.get(ActionClassNames.INPUT_PORT_ACTION, metadata.boxedIdType(),
                domainType, commandType(metadata, transition), domainType))
            .addField(FieldSpec.builder(portType, portField, Modifier.PRIVATE, Modifier.FINAL).build());
        guardWeaver.addCollaborator(builder);
        builder.addMethod(constructor(portType));
        addInheritedPortAccessors(builder);
        builder.addMethod(invokeMethod());

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private MethodSpec constructor(final ClassName portType) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(portType, portField).addModifiers(Modifier.FINAL).build());
        guardWeaver.contributeConstructorParameter(constructor);
        constructor.addStatement(ASSIGN, portField, portField);
        guardWeaver.contributeConstructorAssignment(constructor);
        return constructor.build();
    }

    private void addInheritedPortAccessors(final TypeSpec.Builder builder) {

        builder.addMethod(MethodSpec.methodBuilder(GET_OUTPUT_PORT_SAVE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_SAVE, domainType))
            .addStatement(RETURN_FIELD, portField)
            .build());
        builder.addMethod(MethodSpec.methodBuilder("getOutputPortFindById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(
                ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_FIND_BY_ID, metadata.boxedIdType(), domainType))
            .addStatement(RETURN_FIELD, portField)
            .build());
        builder.addMethod(MethodSpec.methodBuilder("getModelClass")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Class.class), domainType))
            .addStatement("return $T.class", domainType)
            .build());
    }

    private MethodSpec invokeMethod() {

        final TypeName stateType = stateType();
        final String stateField = metadata.stateMachine().stateField();
        final MethodSpec.Builder method = MethodSpec.methodBuilder("invoke")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(domainType)
            .addParameter(ParameterSpec.builder(commandType(metadata, transition), COMMAND_PARAM)
                .addModifiers(Modifier.FINAL)
                .build());
        final MethodSpec.Builder body = MethodSpec.methodBuilder("body");

        body.addStatement("final $T entity = loadEntity($N.id())", domainType, COMMAND_PARAM);
        guardWeaver.weave(body);
        final CodeBlock setStateMerge
            = CodeBlock.of("entity.toBuilder().$L($T.$L).build()", stateField, stateType, transition.to());

        guardWeaver.emitTransitionReturn(body, setStateMerge);
        method.addCode(guardWeaver.inPartyScope(body.build().code));
        return method.build();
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
