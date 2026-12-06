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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;

/**
 * Decides which Bean Validation groups a write is validated against, on
 * every transport.
 *
 * <p>
 * A replacement is validated against the entity's
 * {@code @GenerateDto(validationGroups = ...)} — the default group when it
 * declares none — then its {@code replaceGroups}. A create is validated
 * against the same base groups, then the framework's
 * {@code RequiredOnCreate} group, which checks the fields a create must carry
 * and a replacement may omit, then the entity's {@code createGroups}. The REST
 * controller, the gRPC service, the message consumers and the command-line
 * commands all name the groups resolved here, so a value refused over one
 * transport is refused over every other.
 * </p>
 *
 * {@snippet :
 *
 * List<ClassName> groups = WriteValidationGroups.createGroups(metadata.dtoContext().validationGroups());
 * // [Default, RequiredOnCreate] for an entity declaring no groups
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class WriteValidationGroups {

    private WriteValidationGroups() {

        // Not instantiable
    }

    /**
     * Returns the groups a create is validated against, in order.
     *
     * {@snippet :
     *
     * List<ClassName> groups = WriteValidationGroups.createGroups(declared);
     * }
     *
     * @param  declared the entity's declared validation groups.
     * @return          the create groups.
     */
    public static List<ClassName> createGroups(final ValidationGroupsConfig declared) {

        final Set<ClassName> groups = baseGroups(declared);

        groups.add(ProcessorClassNames.REQUIRED_ON_CREATE);
        declared.create().forEach(fqn -> groups.add(ClassName.bestGuess(fqn)));
        return List.copyOf(groups);
    }

    /**
     * Returns the groups a replacement is validated against, in order.
     *
     * {@snippet :
     *
     * List<ClassName> groups = WriteValidationGroups.replaceGroups(declared);
     * }
     *
     * @param  declared the entity's declared validation groups.
     * @return          the replacement groups.
     */
    public static List<ClassName> replaceGroups(final ValidationGroupsConfig declared) {

        final Set<ClassName> groups = baseGroups(declared);

        declared.replace().forEach(fqn -> groups.add(ClassName.bestGuess(fqn)));
        return List.copyOf(groups);
    }

    /**
     * Returns the groups as a generated {@code List.of(A.class, B.class)}
     * literal.
     *
     * {@snippet :
     *
     * CodeBlock literal = WriteValidationGroups.listLiteral(WriteValidationGroups.createGroups(declared));
     * // List.of(Default.class, RequiredOnCreate.class)
     * }
     *
     * @param  groups the groups, in order.
     * @return        the list literal.
     */
    public static CodeBlock listLiteral(final List<ClassName> groups) {

        return CodeBlock.of("$T.of($L)", List.class,
            CodeBlock.join(groups.stream().map(group -> CodeBlock.of("$T.class", group)).toList(), ", "));
    }

    private static Set<ClassName> baseGroups(final ValidationGroupsConfig declared) {

        final Set<ClassName> groups = new LinkedHashSet<>();

        if (declared.everyWrite().isEmpty()) {

            groups.add(ProcessorClassNames.DEFAULT_GROUP);
        } else {

            declared.everyWrite().forEach(fqn -> groups.add(ClassName.bestGuess(fqn)));
        }
        return groups;
    }
}
