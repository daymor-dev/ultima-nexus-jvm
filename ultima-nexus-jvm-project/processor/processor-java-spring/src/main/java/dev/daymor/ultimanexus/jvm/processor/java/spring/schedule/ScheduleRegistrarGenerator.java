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

package dev.daymor.ultimanexus.jvm.processor.java.spring.schedule;

import java.time.Duration;
import java.time.ZoneId;
import java.util.List;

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
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.schedule.ScheduleDirective;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;

/**
 * Generates the {@code {Entity}ScheduleRegistrar} — the configuration that
 * binds each {@code @Schedule} declaration to the scheduling port, so an
 * annotated action actually fires on its cadence.
 *
 * <p>
 * The registrar is a {@code @Configuration} implementing
 * {@code InitializingBean}: it injects the neutral {@code ScheduledTaskPort}
 * alongside the use-case bean of every scheduled action, and registers one
 * {@code ScheduleDefinition} per declaration once the context is wired. The
 * clock therefore drives exactly the use case a REST or messaging request
 * would, keeping the schedule a peer input transport rather than a parallel
 * code path.
 * </p>
 *
 * <p>
 * On a reactive entity the use case answers a publisher, so the registrar
 * hands the port that publisher through {@code registerReactive}: the backend
 * subscribes on each firing and the run ends with the publisher, with no thread
 * blocked in between.
 * </p>
 *
 * <p>
 * Only a target-free action can be scheduled: a static factory, a static
 * query, or a bulk mutation. The remaining shapes need an entity id the
 * clock cannot supply, and are rejected at build time by
 * {@link SchedulableActions} rather than silently never firing.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new ScheduleRegistrarGenerator(metadata, directives, naming, "proc.Name", false).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduleDirective
 * @since  0.9.0
 */
@Internal
public final class ScheduleRegistrarGenerator {

    /** The suffix of the generated registrar type. */
    public static final String REGISTRAR_SUFFIX = "ScheduleRegistrar";

    /** The injected scheduling-port field name. */
    private static final String PORT_FIELD = "scheduledTaskPort";

    /** The per-tenant runner field name, injected for a tenant-scoped entity. */
    private static final String TENANT_TASKS_FIELD = "tenantScheduledTasks";

    /** Constructor-body assignment template. */
    private static final String ASSIGN = "this.$N = $N";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The scheduled actions, paired with their declarations, in source order. */
    private final List<ScheduledAction> scheduledActions;

    /** The shared action naming helper. */
    private final ActionNaming naming;

    /** The canonical processor name for {@code @Generated}. */
    private final String processorName;

    /** Whether the use cases answer a publisher, registered through the port's publisher form. */
    private final boolean reactive;

    /**
     * Creates a registrar generator for one entity's scheduled actions.
     *
     * @param metadata         the entity metadata.
     * @param scheduledActions the scheduled actions in source order.
     * @param naming           the shared action naming helper.
     * @param processorName    the canonical processor name.
     * @param reactive         whether the entity's use cases answer a publisher.
     */
    public ScheduleRegistrarGenerator(
        final EntityMetadata metadata, final List<ScheduledAction> scheduledActions, final ActionNaming naming,
        final String processorName, final boolean reactive) {

        this.metadata = metadata;
        this.scheduledActions = List.copyOf(scheduledActions);
        this.naming = naming;
        this.processorName = processorName;
        this.reactive = reactive;
    }

    /**
     * Returns the generated registrar type's simple name for an entity.
     *
     * @param  metadata the entity metadata.
     * @return          the {@code {Entity}ScheduleRegistrar} simple name.
     */
    public static String registrarSimpleName(final EntityMetadata metadata) {

        return metadata.entitySimpleName() + REGISTRAR_SUFFIX;
    }

    /**
     * Generates the registrar configuration as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(registrarSimpleName(metadata))
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(SpringScheduleClassNames.CONFIGURATION)
                .addMember("proxyBeanMethods", "$L", false)
                .build())
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build())
            .addSuperinterface(SpringScheduleClassNames.INITIALIZING_BEAN)
            .addJavadoc(classJavadoc());

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        addInjectedField(builder, constructor, SpringScheduleClassNames.SCHEDULED_TASK_PORT, PORT_FIELD);

        if (metadata.tenantScoped()) {

            addTenantTasks(builder, constructor);
        }

        for (final ScheduledAction scheduled: scheduledActions) {

            addInjectedField(builder, constructor, naming.useCaseType(scheduled.action()),
                useCaseField(scheduled.action()));
        }
        builder.addMethod(constructor.build());
        builder.addMethod(afterPropertiesSet());

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private CodeBlock classJavadoc() {

        return CodeBlock.builder()
            .add("Registers the scheduled $L use cases against the scheduling port.\n\n", metadata.entitySimpleName())
            .add("<p>\nEach declaration fires the same use case a request-driven transport would,\n")
            .add("so a scheduled run and a manual invocation share one code path.\n</p>\n")
            .build();
    }

    private static void addInjectedField(
        final TypeSpec.Builder builder, final MethodSpec.Builder constructor, final TypeName type,
        final String fieldName) {

        builder.addField(FieldSpec.builder(type, fieldName, Modifier.PRIVATE, Modifier.FINAL).build());
        constructor.addParameter(ParameterSpec.builder(type, fieldName).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN, fieldName, fieldName);
    }

    // The runner is the blocking one for a use case that runs on the calling thread, and the reactive one for a use
    // case that answers a publisher: it writes each tenant into the context of that tenant's run.
    private void addTenantTasks(final TypeSpec.Builder builder, final MethodSpec.Builder constructor) {

        final ClassName runner = tenantRunner();

        builder.addField(FieldSpec.builder(runner, TENANT_TASKS_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        constructor
            .addParameter(
                ParameterSpec
                    .builder(ParameterizedTypeName.get(SpringScheduleClassNames.OBJECT_PROVIDER, runner),
                        TENANT_TASKS_FIELD)
                    .addModifiers(Modifier.FINAL)
                    .build())
            .addStatement("this.$N = $N.getIfAvailable($T::unavailable)", TENANT_TASKS_FIELD, TENANT_TASKS_FIELD,
                runner);
    }

    private ClassName tenantRunner() {

        if (reactive) {

            return SpringScheduleClassNames.REACTIVE_TENANT_TASKS;
        }
        return SpringScheduleClassNames.TENANT_SCHEDULED_TASKS;
    }

    private MethodSpec afterPropertiesSet() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("afterPropertiesSet")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC);

        for (final ScheduledAction scheduled: scheduledActions) {

            method.addStatement("$N.$L($L, $L)", PORT_FIELD, registration(), definitionOf(scheduled.directive()),
                task(scheduled));
        }
        return method.build();
    }

    // A schedule fires with no tenant, and a tenant-scoped store refuses to run without one: the use case of a
    // tenant-scoped entity runs once per tenant the application lists, with that tenant bound.
    private CodeBlock task(final ScheduledAction scheduled) {

        final CodeBlock invocation = CodeBlock.of("() -> $N.invoke($L)", useCaseField(scheduled.action()),
            commandArgument(scheduled.action()));

        if (metadata.tenantScoped()) {

            return CodeBlock.of("$N.perTenant($S, $L)", TENANT_TASKS_FIELD, scheduled.directive().name(), invocation);
        }
        return invocation;
    }

    private String registration() {

        if (reactive) {

            return "registerReactive";
        }
        return "register";
    }

    private CodeBlock definitionOf(final ScheduleDirective directive) {

        if (directive.isFixedRate()) {

            return CodeBlock.of("$T.fixedRate($S, $L, $L)", SpringScheduleClassNames.SCHEDULE_DEFINITION,
                directive.name(), millis(directive.fixedRate()), millis(directive.initialDelay()));
        }

        if (directive.isFixedDelay()) {

            return CodeBlock.of("$T.fixedDelay($S, $L, $L)", SpringScheduleClassNames.SCHEDULE_DEFINITION,
                directive.name(), millis(directive.fixedDelay()), millis(directive.initialDelay()));
        }
        return CodeBlock.of("$T.cron($S, $S, $L, $L)", SpringScheduleClassNames.SCHEDULE_DEFINITION, directive.name(),
            directive.cron(), zoneOf(directive), millis(directive.initialDelay()));
    }

    private static CodeBlock zoneOf(final ScheduleDirective directive) {

        if (directive.zone().isEmpty()) {

            return CodeBlock.of("$T.systemDefault()", ZoneId.class);
        }
        return CodeBlock.of("$T.of($S)", ZoneId.class, directive.zone());
    }

    private static CodeBlock millis(final long value) {

        if (value <= 0) {

            return CodeBlock.of("$T.ZERO", Duration.class);
        }
        return CodeBlock.of("$T.ofMillis($LL)", Duration.class, value);
    }

    private CodeBlock commandArgument(final ActionDescriptor action) {

        if (action.isBulk()) {

            return CodeBlock.of("new $T($T.empty())", naming.commandType(action),
                SpringScheduleClassNames.FILTER_REQUEST);
        }
        return CodeBlock.of("new $T()", naming.commandType(action));
    }

    private String useCaseField(final ActionDescriptor action) {

        return NamingConventions.decapitalize(naming.useCaseType(action).simpleName());
    }
}
