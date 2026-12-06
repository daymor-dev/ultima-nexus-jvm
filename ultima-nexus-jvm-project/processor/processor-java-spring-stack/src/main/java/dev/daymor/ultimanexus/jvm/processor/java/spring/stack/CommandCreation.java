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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.ChildrenCreation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ChildrenCreationCommandSource;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ChildrenCreationGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * One parent's creation together with its children, as a command line or a message drives it: the types the command
 * is rebuilt into and the use case it calls.
 *
 * {@snippet :
 *
 * ClassName command = new CommandCreation(childMeta, creation, "proc.Name").commandType();
 * }
 *
 * @param  metadata      the child entity metadata.
 * @param  creation      what the parent declared.
 * @param  processorName the processor name for {@code @Generated}.
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
record CommandCreation(EntityMetadata metadata, ChildrenCreation creation, String processorName) {

    /**
     * Returns the type of the command the body is rebuilt into.
     *
     * @return the command type.
     */
    ClassName commandType() {

        return ChildrenCreationCommandSource.commandType(metadata, creation);
    }

    /**
     * Returns the source of the command record.
     *
     * @return the record source.
     */
    String commandSource() {

        return new ChildrenCreationCommandSource(metadata, creation, processorName).source();
    }

    /**
     * Returns the type of the use case storing the parent with its children.
     *
     * @return the use case type.
     */
    ClassName useCaseType() {

        return ChildrenCreationGenerator.serviceType(metadata, creation);
    }

    /**
     * Returns the parent's domain model.
     *
     * @return the parent model type.
     */
    ClassName parentModel() {

        return creation.parentTypology().domainTypeOr(creation.parentSource());
    }

    /**
     * Returns the child's domain model.
     *
     * @return the child model type.
     */
    ClassName childModel() {

        return DomainTypes.domainOf(metadata);
    }
}
