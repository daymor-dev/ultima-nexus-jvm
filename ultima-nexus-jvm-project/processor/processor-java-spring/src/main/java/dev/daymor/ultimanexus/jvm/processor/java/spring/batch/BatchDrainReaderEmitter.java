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

package dev.daymor.ultimanexus.jvm.processor.java.spring.batch;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Properties;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.annotation.BatchSource;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobSpec;

/**
 * Emits the reader bean of a generated messaging-drain step, for a Kafka topic
 * or a JMS queue.
 *
 * <p>
 * A drain ingests a backlog: it reads until the destination stays empty for
 * {@value #IDLE_SECONDS} seconds, then the step completes. The Kafka reader is
 * step-scoped, so every run discovers the topic's current partitions and opens
 * a fresh consumer. It starts from the application's own consumer settings, so
 * the broker connection is whatever Spring Boot resolved, and it reads from the
 * offsets its consumer group committed — a drain resumes after the last record
 * a previous run ingested instead of re-reading the topic, and a group that has
 * committed nothing starts at the earliest record. Each record value is decoded
 * from JSON onto the step's item type. The JMS reader drains the named queue
 * through a template of its own, so the destination and the receive timeout
 * never leak into the application's shared {@code JmsTemplate}; it converts each
 * message with that template's message converter.
 * </p>
 *
 * {@snippet :
 * builder.addMethod(BatchDrainReaderEmitter.reader(spec, ClassName.get("com.example", "Order")));
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchReaderEmitter
 * @since  0.9.0
 */
final class BatchDrainReaderEmitter {

    /** The seconds a drain waits on an empty destination before it completes. */
    static final int IDLE_SECONDS = 5;

    /** The reader bean-name suffix. */
    private static final String READER_SUFFIX = "Reader";

    /** The consumer-factory parameter name backing a Kafka drain reader. */
    private static final String CONSUMER_FACTORY = "consumerFactory";

    /** The consumer-properties local variable name. */
    private static final String PROPERTIES = "consumerProperties";

    /** The discovered-partitions local variable name. */
    private static final String PARTITIONS = "partitions";

    /** The JMS-template parameter name backing a JMS drain reader. */
    private static final String JMS_TEMPLATE = "jmsTemplate";

    /** The drain-owned JMS-template local variable name. */
    private static final String DRAIN_TEMPLATE = "drainTemplate";

    /** The offset reset a consumer group with no committed offset starts from. */
    private static final String EARLIEST = "earliest";

    /** The JSON deserializer property naming the type a record value decodes to. */
    private static final String VALUE_DEFAULT_TYPE = "spring.json.value.default.type";

    /** The JSON deserializer property that, when off, ignores a producer's type headers. */
    private static final String USE_TYPE_HEADERS = "spring.json.use.type.headers";

    /** The statement setting one consumer property the application may already have set. */
    private static final String PUT_IF_ABSENT = "$N.putIfAbsent($T.$L, $S)";

    /** The statement forcing one consumer property to a class literal. */
    private static final String PUT_CLASS = "$N.put($T.$L, $T.class)";

    private BatchDrainReaderEmitter() {

        // Not instantiable
    }

    /**
     * Builds the drain reader bean for the spec's broker.
     *
     * {@snippet :
     *
     * MethodSpec reader = BatchDrainReaderEmitter.reader(spec, ClassName.get("com.example", "Order"));
     * }
     *
     * @param  spec the drain job spec
     * @param  item the type each drained record decodes to
     * @return      the reader bean method
     */
    static MethodSpec reader(final BatchJobSpec spec, final TypeName item) {

        if (spec.source() == BatchSource.JMS) {

            return jmsReader(spec, item);
        }
        return kafkaReader(spec, item);
    }

    private static MethodSpec kafkaReader(final BatchJobSpec spec, final TypeName item) {

        final String readerName = spec.name() + READER_SUFFIX;
        final ClassName string = ClassName.get(String.class);
        final WildcardTypeName any = WildcardTypeName.subtypeOf(Object.class);
        final ClassName properties = ClassName.get(Properties.class);
        final ClassName consumerConfig = SpringBatchClassNames.CONSUMER_CONFIG;

        return MethodSpec.methodBuilder(readerName)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringBatchClassNames.BEAN)
            .addAnnotation(SpringBatchClassNames.STEP_SCOPE)
            .returns(ParameterizedTypeName.get(SpringBatchClassNames.KAFKA_ITEM_READER, string, item))
            .addParameter(ParameterizedTypeName.get(SpringBatchClassNames.CONSUMER_FACTORY, any, any), CONSUMER_FACTORY,
                Modifier.FINAL)
            .addStatement("final $T $N = new $T()", properties, PROPERTIES, properties)
            .addStatement("$N.putAll($N.getConfigurationProperties())", PROPERTIES, CONSUMER_FACTORY)
            .addStatement(PUT_IF_ABSENT, PROPERTIES, consumerConfig, "GROUP_ID_CONFIG", spec.name())
            .addStatement(PUT_IF_ABSENT, PROPERTIES, consumerConfig, "AUTO_OFFSET_RESET_CONFIG", EARLIEST)
            .addStatement(PUT_CLASS, PROPERTIES, consumerConfig, "KEY_DESERIALIZER_CLASS_CONFIG",
                SpringBatchClassNames.STRING_DESERIALIZER)
            .addStatement(PUT_CLASS, PROPERTIES, consumerConfig, "VALUE_DESERIALIZER_CLASS_CONFIG",
                SpringBatchClassNames.JACKSON_JSON_DESERIALIZER)
            .addStatement("$N.put($S, $T.class.getName())", PROPERTIES, VALUE_DEFAULT_TYPE, item)
            .addStatement("$N.put($S, false)", PROPERTIES, USE_TYPE_HEADERS)
            .addStatement("final $T<$T> $N", List.class, Integer.class, PARTITIONS)
            .beginControlFlow("try ($T<?, ?> probe = $N.createConsumer())", SpringBatchClassNames.KAFKA_CONSUMER,
                CONSUMER_FACTORY)
            .addStatement("$N = probe.partitionsFor($S).stream().map($T::partition).toList()", PARTITIONS,
                spec.destination(), SpringBatchClassNames.PARTITION_INFO)
            .endControlFlow()
            .beginControlFlow("if ($N.isEmpty())", PARTITIONS)
            .addStatement("throw new $T($S)", IllegalStateException.class,
                "The Kafka topic " + spec.destination() + " has no partition to drain")
            .endControlFlow()
            .addCode("return new $T<$T, $T>().name($S)\n", SpringBatchClassNames.KAFKA_ITEM_READER_BUILDER, string,
                item, readerName)
            .addCode("    .consumerProperties($N)\n", PROPERTIES)
            .addCode("    .topic($S)\n", spec.destination())
            .addCode("    .partitions($N)\n", PARTITIONS)
            .addCode("    .partitionOffsets(new $T<>())\n", HashMap.class)
            .addCode("    .pollTimeout($T.ofSeconds($L))\n", Duration.class, IDLE_SECONDS)
            .addStatement("    .build()")
            .build();
    }

    private static MethodSpec jmsReader(final BatchJobSpec spec, final TypeName item) {

        final ClassName jmsTemplate = SpringBatchClassNames.JMS_TEMPLATE;

        return MethodSpec.methodBuilder(spec.name() + READER_SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringBatchClassNames.BEAN)
            .returns(ParameterizedTypeName.get(SpringBatchClassNames.ITEM_READER, item))
            .addParameter(jmsTemplate, JMS_TEMPLATE, Modifier.FINAL)
            .addStatement("final $T $N = new $T($T.requireNonNull($N.getConnectionFactory(), $S))", jmsTemplate,
                DRAIN_TEMPLATE, jmsTemplate, Objects.class, JMS_TEMPLATE, "connectionFactory")
            .addStatement("$N.setMessageConverter($N.getMessageConverter())", DRAIN_TEMPLATE, JMS_TEMPLATE)
            .addStatement("$N.setDestinationResolver($N.getDestinationResolver())", DRAIN_TEMPLATE, JMS_TEMPLATE)
            .addStatement("$N.setDefaultDestinationName($S)", DRAIN_TEMPLATE, spec.destination())
            .addStatement("$N.setReceiveTimeout($T.ofSeconds($L).toMillis())", DRAIN_TEMPLATE, Duration.class,
                IDLE_SECONDS)
            .addStatement("return new $T<$T>().jmsTemplate($N).itemType($T.class).build()",
                SpringBatchClassNames.JMS_ITEM_READER_BUILDER, item, DRAIN_TEMPLATE, item)
            .build();
    }
}
