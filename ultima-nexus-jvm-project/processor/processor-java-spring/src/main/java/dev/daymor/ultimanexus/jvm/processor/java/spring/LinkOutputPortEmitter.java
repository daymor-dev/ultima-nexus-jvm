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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;

/**
 * Emits the driven output port backing a many-to-many link surface.
 *
 * <p>
 * The link stack's service, input adapter and controller are the same
 * whichever store holds the rows — only the output port touches the
 * database. That one file is therefore chosen by the entity's persistence
 * backend: the JPA backend writes it against an {@code EntityManager} and
 * Spring Data repositories, a jOOQ backend against the join table's
 * columns. Keeping the choice behind this interface means adding a
 * backend means implementing it, never editing the shared link stack.
 * </p>
 *
 * {@snippet :
 *
 * List<JavaFile> files = new ManyToManyStackGenerator(metadata, rel, repositoryType, joinEntityType, keyType,
 *     processorName, new JpaLinkOutputPortEmitter()).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    ManyToManyStackGenerator
 * @since  0.9.0
 */
@FunctionalInterface
public interface LinkOutputPortEmitter {

    /**
     * Emits the link output port for the supplied stack.
     *
     * @param  context    the link surface being generated.
     * @param  outputPort the class name the port must be emitted under.
     * @return            the generated output port.
     */
    JavaFile emit(LinkStackContext context, ClassName outputPort);
}
