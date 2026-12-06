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
import java.util.List;
import java.util.function.Consumer;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.ChildrenCreation;
import dev.daymor.ultimanexus.jvm.processor.common.ChildrenCreationRequirements;
import dev.daymor.ultimanexus.jvm.processor.common.DomainReferences;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ChildrenCreationGenerator;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Emits what a parent's {@code CREATE_WITH_CHILDREN} asks of the child's stack: a
 * request storing the parent together with its children in one transaction.
 *
 * <p>
 * The declaration sits on the parent's collection, but only the child holds the
 * key tying its rows to the parent and the types it is written with, so the
 * child's stack serves it, as it does a read the parent declared. A declaration
 * this stack cannot serve is reported as a note on the child naming what is
 * missing, rather than left to answer {@code 404} at run time. It needs a
 * blocking REST input, a DTO topology on both entities, a child that saves, and
 * a child that holds its parent as the parent's domain type and leaves it
 * nullable, because a child in the request names no parent: it takes the one
 * being created.
 * </p>
 *
 * {@snippet :
 *
 * new ChildrenCreationCoordinator(metadata, processorName, notes).appendTo(files);
 * }
 *
 * @param  metadata      the child entity metadata scanned for parents asking for it
 * @param  processorName the canonical processor name forwarded to each generator
 * @param  notes         receives each declaration that cannot be served, and why
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
record ChildrenCreationCoordinator(EntityMetadata metadata, String processorName, Consumer<String> notes) {

    /**
     * Appends the use case and the controller of every parent asking for it.
     *
     * @param sink the destination list of Java files
     */
    void appendTo(final List<JavaFile> sink) {

        for (final Served served: generators(notes)) {

            final ChildrenCreationGenerator generator = served.generator();

            sink.add(generator.service());
            sink.add(generator.controller());
        }
    }

    /**
     * Writes the request and response records of every parent asking for it, and
     * the command a command line or a message is rebuilt into when the child
     * carries either input.
     *
     * @param environment the environment the records are written through
     * @param origin      the declaration the records were generated from
     */
    void writeRecords(final SourceEnvironment environment, final SourceElement origin) {

        for (final Served served: generators(notes)) {

            final ChildrenCreationGenerator generator = served.generator();

            environment.output()
                .writeSource(generator.records().requestName(), generator.records().requestSource(), origin);
            environment.output()
                .writeSource(generator.records().responseName(), generator.records().responseSource(), origin);
        }

        for (final CommandCreation command: commandCreations()) {

            environment.output().writeSource(command.commandType().canonicalName(), command.commandSource(), origin);
        }
    }

    /**
     * Returns the creations the child's command line can drive.
     *
     * @return the creations, empty when the child carries no command line input.
     */
    List<CommandCreation> cliCreations() {

        if (carriesCli()) {

            return commandCreations();
        }
        return List.of();
    }

    /**
     * Returns the creations the child's broker messages can drive.
     *
     * @return the creations, empty when the child carries no messaging input.
     */
    List<CommandCreation> messagingCreations() {

        if (carriesMessaging()) {

            return commandCreations();
        }
        return List.of();
    }

    private List<CommandCreation> commandCreations() {

        if (!carriesCli() && !carriesMessaging()) {

            return List.of();
        }
        return generators(note -> {}).stream()
            .map(Served::creation)
            .filter(creation -> ChildrenCreationRequirements.unservedCommand(creation).isEmpty())
            .map(creation -> new CommandCreation(metadata, creation, processorName))
            .toList();
    }

    private boolean carriesCli() {

        return metadata.adapterPlan().hasCliInput() && metadata.adapterPlan().carriesCliOperation(CrudOperation.SAVE);
    }

    private boolean carriesMessaging() {

        return metadata.adapterPlan().hasMessagingInput()
            && metadata.adapterPlan().carriesMessagingOperation(CrudOperation.SAVE);
    }

    private List<Served> generators(final Consumer<String> sink) {

        final List<Served> generators = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!property.isRelationship()) {

                continue;
            }
            final RelationshipDescriptor rel = property.relationship();
            final ChildrenCreation creation = rel.inverseReads().creation();

            if (rel.type() != RelationshipDescriptor.Type.MANY_TO_ONE || creation == null) {

                continue;
            }
            final String unserved = ChildrenCreationRequirements.unserved(metadata, property, creation);

            if (unserved.isEmpty()) {

                generators.add(new Served(new ChildrenCreationGenerator(metadata, rel, processorName,
                    DomainReferences.domainFieldType(metadata, property)), creation));
                noteUnservedCommand(creation, sink);
            } else {

                sink.accept(declaration(creation) + metadata.entitySimpleName() + " cannot serve: " + unserved);
            }
        }
        return generators;
    }

    private void noteUnservedCommand(final ChildrenCreation creation, final Consumer<String> sink) {

        final String unserved = ChildrenCreationRequirements.unservedCommand(creation);

        if (!unserved.isEmpty() && (carriesCli() || carriesMessaging())) {

            sink.accept(declaration(creation)
                + metadata.entitySimpleName()
                + " serves over REST but not as a command: "
                + unserved);
        }
    }

    private static String declaration(final ChildrenCreation creation) {

        return creation.parentSource().simpleName()
            + '.'
            + creation.collection()
            + " declares CREATE_WITH_CHILDREN, which ";
    }

    private record Served(ChildrenCreationGenerator generator, ChildrenCreation creation) {}
}
