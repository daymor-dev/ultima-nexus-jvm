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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the relay half of a generated {@code {Entity}MessagingFT} for a
 * store-free messaging entity — one that relays each inbound command as a
 * published event instead of persisting it.
 *
 * <p>
 * Each carried command gets its {@code FTMessagingRelay*} suite, its consumer
 * named in {@code spring.cloud.function.definition}, and the recorder the suite
 * reads the published events from. The events are observed on the in-process
 * publisher, so the test pins the in-process delivery backend: which broker an
 * application forwards its events to is the publisher's concern, proven by that
 * publisher's own tests, while this suite proves the command was relayed.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    MessagingSuiteGates#relaysAsEvents(EntityMetadata)
 * @since  0.9.0
 */
final class MessagingRelayAccessMethods {

    /** Pins the in-process event delivery the recorder observes. */
    static final String IN_PROCESS_EVENTS_PROPERTY = "ultima-nexus.events.backend=spring";

    /** The recorder field name. */
    private static final String RECORDER_FIELD = "relayedEventRecorder";

    private MessagingRelayAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether any relay suite applies to the entity.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when at least one command is relayed as an
     *                  event
     */
    static boolean applies(final EntityMetadata metadata) {

        return MessagingSuiteGates.relaySaveCarried(metadata)
            || MessagingSuiteGates.relayUpdateCarried(metadata)
            || MessagingSuiteGates.relayDeleteCarried(metadata);
    }

    /**
     * Returns the consumer bean names the relay suites drive, so they are named in
     * {@code spring.cloud.function.definition}.
     *
     * @param  metadata the entity metadata
     * @param  prefix   the entity's consumer bean-name prefix
     * @return          the relayed consumer bean names, in save / update / delete
     *                  order
     */
    static List<String> consumerNames(final EntityMetadata metadata, final String prefix) {

        final List<String> consumers = new ArrayList<>();

        if (MessagingSuiteGates.relaySaveCarried(metadata)) {

            consumers.add(prefix + "Save");
        }

        if (MessagingSuiteGates.relayUpdateCarried(metadata)) {

            consumers.add(prefix + "Update");
        }

        if (MessagingSuiteGates.relayDeleteCarried(metadata)) {

            consumers.add(prefix + "Delete");
        }
        return consumers;
    }

    /**
     * Returns the relay suites the generated test implements.
     *
     * @param  metadata the entity metadata
     * @return          the relay suite interfaces, in save / update / delete order
     */
    static List<ClassName> mixins(final EntityMetadata metadata) {

        final List<ClassName> interfaces = new ArrayList<>();

        if (MessagingSuiteGates.relaySaveCarried(metadata)) {

            interfaces.add(SpringTestClassNames.FT_MESSAGING_RELAY_SAVE_TEST);
        }

        if (MessagingSuiteGates.relayUpdateCarried(metadata)) {

            interfaces.add(SpringTestClassNames.FT_MESSAGING_RELAY_UPDATE_TEST);
        }

        if (MessagingSuiteGates.relayDeleteCarried(metadata)) {

            interfaces.add(SpringTestClassNames.FT_MESSAGING_RELAY_DELETE_TEST);
        }
        return interfaces;
    }

    /**
     * Adds the recorder field and the relay-suite hooks when a relay suite
     * applies.
     *
     * @param typeBuilder the messaging FT class builder
     * @param metadata    the entity metadata
     * @param savePayload the serialized save payload, reused as the update
     *                    payload
     */
    static void addAll(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final String savePayload) {

        if (!applies(metadata)) {

            return;
        }
        typeBuilder
            .addField(FieldSpec.builder(SpringTestClassNames.RELAYED_EVENT_RECORDER, RECORDER_FIELD, Modifier.PRIVATE)
                .addAnnotation(SpringTestClassNames.AUTOWIRED)
                .build());
        typeBuilder.addMethod(MethodSpec.methodBuilder("getRelayedEventRecorder")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.RELAYED_EVENT_RECORDER)
            .addStatement("return $N", RECORDER_FIELD)
            .build());

        if (MessagingSuiteGates.relayUpdateCarried(metadata)) {

            typeBuilder.addMethod(EntityMessagingFunctionalTestEmitter.updatePayloadMethod(savePayload));
        }
    }
}
