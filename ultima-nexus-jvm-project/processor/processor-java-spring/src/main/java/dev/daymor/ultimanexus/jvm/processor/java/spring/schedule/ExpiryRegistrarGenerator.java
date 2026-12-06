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

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ChildlessConfig;
import dev.daymor.ultimanexus.jvm.processor.common.expiry.ExpiryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Generates the {@code {Entity}ExpiryRegistrar} — the configuration that schedules the batch delete of an
 * {@code @Expires} entity's expired rows.
 *
 * <p>
 * The registrar is a {@code @Configuration} implementing {@code InitializingBean}: it builds the purge for the
 * entity's table once and registers it with the scheduling port under the declared name and cadence. The purge
 * therefore runs the way every other scheduled task does: claimed through the cluster lock, never overlapping
 * itself, tunable under {@code ultima-nexus.schedule.tasks.<name>.*}, and startable on demand by name.
 * </p>
 *
 * <p>
 * A blocking entity registers a task that runs the purge over a {@code JdbcClient}, one runtime for the JPA, Spring
 * Data JDBC and jOOQ stacks alike. A reactive entity registers the publisher of a purge over a
 * {@code DatabaseClient}, which the backend subscribes to on each firing without blocking a thread.
 * </p>
 *
 * <p>
 * The same registrar form serves {@code @PurgeChildless}: {@link #ExpiryRegistrarGenerator constructor} builds the
 * {@code {Entity}ChildlessRegistrar} that schedules the purge of parents without children.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new ExpiryRegistrarGenerator(metadata, config, "proc.Name", false).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    ExpiryConfig
 * @since  0.9.0
 */
@Internal
public final class ExpiryRegistrarGenerator {

    /** The suffix of the generated registrar type. */
    public static final String REGISTRAR_SUFFIX = "ExpiryRegistrar";

    /** The suffix of the generated registrar type of a childless purge. */
    public static final String CHILDLESS_SUFFIX = "ChildlessRegistrar";

    /** The name constant of the generated registrar. */
    private static final String NAME_CONSTANT = "NAME";

    /** The declared-policy constant of the generated registrar. */
    private static final String DECLARED_CONSTANT = "DECLARED";

    /** The injected scheduling-port field name. */
    private static final String PORT_FIELD = "scheduledTaskPort";

    /** The purge field name. */
    private static final String PURGER_FIELD = "purger";

    /** The policy-resolver field name. */
    private static final String POLICIES_FIELD = "policies";

    /** Constructor-body assignment template. */
    private static final String ASSIGN = "this.$N = $N";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** What the registrar schedules. */
    private final Rule rule;

    /** The canonical processor name for {@code @Generated}. */
    private final String processorName;

    /** Whether the purge answers a publisher. */
    private final boolean reactive;

    /**
     * Creates a registrar generator for one entity's expiry purge.
     *
     * @param metadata      the entity metadata.
     * @param config        the validated {@code @Expires} declaration.
     * @param processorName the canonical processor name.
     * @param reactive      whether the entity is reactive.
     */
    public ExpiryRegistrarGenerator(
        final EntityMetadata metadata, final ExpiryConfig config, final String processorName, final boolean reactive) {

        this.metadata = metadata;
        this.rule = new Rule(config.name(), config.limits(), config.cadence(), REGISTRAR_SUFFIX, expiryTarget(config));
        this.processorName = processorName;
        this.reactive = reactive;
    }

    /**
     * Creates a registrar generator for one entity's childless purge, which generates the
     * {@code {Entity}ChildlessRegistrar}.
     *
     * @param metadata      the parent entity metadata.
     * @param config        the validated {@code @PurgeChildless} declaration.
     * @param processorName the canonical processor name.
     * @param reactive      whether the entity is reactive.
     */
    public ExpiryRegistrarGenerator(
        final EntityMetadata metadata, final ChildlessConfig config, final String processorName,
        final boolean reactive) {

        this.metadata = metadata;
        this.rule
            = new Rule(config.name(), config.limits(), config.cadence(), CHILDLESS_SUFFIX, childlessTarget(config));
        this.processorName = processorName;
        this.reactive = reactive;
    }

    private static CodeBlock expiryTarget(final ExpiryConfig config) {

        final ExpiryConfig.Target target = config.target();
        final CodeBlock.Builder code = CodeBlock.builder()
            .add("new $T($N, $S, $S, $S, $T.$L", SpringScheduleClassNames.EXPIRY_TARGET, NAME_CONSTANT, target.table(),
                target.idColumn(), target.expiryColumn(), SpringScheduleClassNames.EXPIRY_COLUMN, target.columnType());
        final ExpiryConfig.Spent spent = target.spent();

        if (spent != null) {

            if (spent.isFlag()) {

                code.add(", $T.flag($S)", SpringScheduleClassNames.SPENT_COLUMN, spent.column());
            } else {

                code.add(", $T.moment($S, $T.$L)", SpringScheduleClassNames.SPENT_COLUMN, spent.column(),
                    SpringScheduleClassNames.EXPIRY_COLUMN, spent.columnType());
            }
        }
        return code.add(")").build();
    }

    private static CodeBlock childlessTarget(final ChildlessConfig config) {

        final ChildlessConfig.Target target = config.target();
        final CodeBlock.Builder children = CodeBlock.builder();
        boolean first = true;

        for (final ChildlessConfig.Child child: target.children()) {

            if (!first) {

                children.add(", ");
            }
            first = false;
            children.add("new $T($S, $S)", SpringScheduleClassNames.CHILDLESS_CHILD, child.table(), child.keyColumn());
        }
        return CodeBlock.of("new $T($N, $S, $S, $S, $T.$L, $T.of($L))", SpringScheduleClassNames.CHILDLESS_TARGET,
            NAME_CONSTANT, target.table(), target.idColumn(), target.ageColumn(),
            SpringScheduleClassNames.EXPIRY_COLUMN, target.ageType(), List.class, children.build());
    }

    /**
     * Returns the generated registrar type's simple name for an entity.
     *
     * @param  metadata the entity metadata.
     * @return          the {@code {Entity}ExpiryRegistrar} simple name.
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

        final TypeSpec.Builder builder = TypeSpec.classBuilder(metadata.entitySimpleName() + rule.suffix())
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(SpringScheduleClassNames.CONFIGURATION)
                .addMember("proxyBeanMethods", "$L", false)
                .build())
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build())
            .addSuperinterface(SpringScheduleClassNames.INITIALIZING_BEAN)
            .addJavadoc(classJavadoc())
            .addField(FieldSpec.builder(String.class, NAME_CONSTANT, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .initializer("$S", rule.name())
                .build())
            .addField(declaredPolicy())
            .addField(SpringScheduleClassNames.SCHEDULED_TASK_PORT, PORT_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addField(purgerType(), PURGER_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addField(SpringScheduleClassNames.EXPIRY_POLICIES, POLICIES_FIELD, Modifier.PRIVATE, Modifier.FINAL);

        builder.addMethod(constructor());
        builder.addMethod(afterPropertiesSet());
        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private CodeBlock classJavadoc() {

        return CodeBlock.builder()
            .add("Schedules the purge of the expired $L rows.\n\n", metadata.entitySimpleName())
            .add("<p>\nThe purge deletes in bounded, keyed batches and registers with the scheduling port,\n")
            .add("so it is claimed by one instance of a cluster and can be retuned by name.\n</p>\n")
            .build();
    }

    private FieldSpec declaredPolicy() {

        return FieldSpec
            .builder(SpringScheduleClassNames.EXPIRY_POLICY, DECLARED_CONSTANT, Modifier.PRIVATE, Modifier.STATIC,
                Modifier.FINAL)
            .initializer(declaredPolicyInitializer())
            .build();
    }

    private CodeBlock declaredPolicyInitializer() {

        final CodeBlock.Builder policy = CodeBlock.builder()
            .add("new $T($T.ofMillis($LL), $L, $L", SpringScheduleClassNames.EXPIRY_POLICY, Duration.class,
                rule.limits().retention().toMillis(), rule.limits().batchSize(), rule.limits().maxBatches());

        if (!rule.limits().spentRetention().isZero()) {

            policy.add(", $T.ofMillis($LL)", Duration.class, rule.limits().spentRetention().toMillis());
        }
        return policy.add(")").build();
    }

    private TypeName purgerType() {

        if (reactive) {

            return SpringScheduleClassNames.R2DBC_EXPIRY_PURGER;
        }
        return SpringScheduleClassNames.JDBC_EXPIRY_PURGER;
    }

    private TypeName clientType() {

        if (reactive) {

            return SpringScheduleClassNames.DATABASE_CLIENT;
        }
        return SpringScheduleClassNames.JDBC_CLIENT;
    }

    private MethodSpec constructor() {

        return MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(SpringScheduleClassNames.SCHEDULED_TASK_PORT, PORT_FIELD, Modifier.FINAL)
            .addParameter(clientType(), "client", Modifier.FINAL)
            .addParameter(Clock.class, "clock", Modifier.FINAL)
            .addParameter(ParameterizedTypeName.get(SpringScheduleClassNames.OBJECT_PROVIDER,
                SpringScheduleClassNames.EXPIRY_POLICIES), POLICIES_FIELD, Modifier.FINAL)
            .addStatement(ASSIGN, PORT_FIELD, PORT_FIELD)
            .addStatement("this.$N = new $T(client, clock, $L)", PURGER_FIELD, purgerType(), rule.target())
            .addStatement("this.$N = $N.getIfAvailable($T::declared)", POLICIES_FIELD, POLICIES_FIELD,
                SpringScheduleClassNames.EXPIRY_POLICIES)
            .build();
    }

    private MethodSpec afterPropertiesSet() {

        final CodeBlock run = CodeBlock.of("$N.purge($N.resolve($N, $N))", PURGER_FIELD, POLICIES_FIELD, NAME_CONSTANT,
            DECLARED_CONSTANT);

        return MethodSpec.methodBuilder("afterPropertiesSet")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addStatement("$N.$L($L, () -> $L)", PORT_FIELD, registration(), definition(), run)
            .build();
    }

    private String registration() {

        if (reactive) {

            return "registerReactive";
        }
        return "registerReporting";
    }

    private CodeBlock definition() {

        final ExpiryConfig.Cadence cadence = rule.cadence();

        return CodeBlock.of("$T.cron($N, $S, $L, $T.ZERO)", SpringScheduleClassNames.SCHEDULE_DEFINITION, NAME_CONSTANT,
            cadence.cron(), zone(cadence), Duration.class);
    }

    private static CodeBlock zone(final ExpiryConfig.Cadence cadence) {

        if (cadence.zone().isEmpty()) {

            return CodeBlock.of("$T.systemDefault()", ZoneId.class);
        }
        return CodeBlock.of("$T.of($S)", ZoneId.class, cadence.zone());
    }

    /**
     * What a registrar schedules: the name, the declared limits and cadence, and the expression building the target.
     *
     * @param name    the logical schedule name
     * @param limits  the retention and bounds the purge starts with
     * @param cadence when the purge fires
     * @param suffix  the suffix of the generated type
     * @param target  the expression building the purge's target
     */
    private record Rule(
        String name, ExpiryConfig.Limits limits, ExpiryConfig.Cadence cadence, String suffix, CodeBlock target) {}
}
