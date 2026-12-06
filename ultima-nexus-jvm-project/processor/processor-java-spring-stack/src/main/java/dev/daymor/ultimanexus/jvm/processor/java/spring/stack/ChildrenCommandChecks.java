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

import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.WriteValidationGroups;

/**
 * Emits the checks a command line or a message applies to a parent and its
 * children before they are created.
 *
 * <p>
 * The children are checked exactly as the child's own save is: restricted
 * fields as the acting principal, required fields, then Bean Validation over its
 * create groups. The parent is checked by Bean Validation alone, over the default
 * groups of a create, because the child's stack cannot see the parent's own
 * declarations; a parent restricting a field is therefore never offered as a
 * command (see {@code ChildrenCreationRequirements#unservedCommand}).
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock parent = ChildrenCommandChecks.parent(generator);
 *
 * CodeBlock child = ChildrenCommandChecks.child(metadata, generator, actingRoles);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ChildrenCommandChecks {

    private ChildrenCommandChecks() {

        // Not instantiable
    }

    /**
     * Returns the expression of the check applied to the parent.
     *
     * @param  generator the creation the command drives.
     * @return           the {@code CommandWriteCheck} expression.
     */
    static CodeBlock parent(final CommandCreation generator) {

        final ValidationGroupsConfig none = ValidationGroupsConfig.NONE;
        final String validators = CommandFieldAccessEmission.validatorsParameter().name;

        return CodeBlock.of("$N.getIfAvailable($T::none).<$T>checking($L, $L)", validators,
            ProcessorClassNames.COMMAND_VALIDATOR, generator.parentModel(),
            WriteValidationGroups.listLiteral(WriteValidationGroups.createGroups(none)),
            WriteValidationGroups.listLiteral(WriteValidationGroups.replaceGroups(none)));
    }

    /**
     * Returns the expression of the check applied to each child.
     *
     * @param  metadata    the child entity metadata.
     * @param  generator   the creation the command drives.
     * @param  actingRoles the expression yielding the acting principal's roles.
     * @return             the {@code CommandWriteCheck} expression.
     */
    static
        CodeBlock child(final EntityMetadata metadata, final CommandCreation generator, final CodeBlock actingRoles) {

        return new CommandFieldAccessEmission(metadata, generator.childModel()).writeChecks(actingRoles);
    }
}
