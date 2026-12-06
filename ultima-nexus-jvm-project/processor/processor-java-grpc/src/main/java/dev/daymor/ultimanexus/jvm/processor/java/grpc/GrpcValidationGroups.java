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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.WriteValidationGroups;

/**
 * Emits the validation of a gRPC procedure's request body, against the
 * groups {@link WriteValidationGroups} resolves for every transport — so a
 * body refused over REST is refused over gRPC.
 *
 * {@snippet :
 *
 * CodeBlock body = GrpcValidationGroups.validated(metadata, false, CodeBlock.of("toRequestBody(payload)"));
 * // BeanValidation.validated(validator, toRequestBody(payload), Default.class, RequiredOnCreate.class)
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcServiceClassGenerator
 * @since  0.9.0
 */
final class GrpcValidationGroups {

    /** The application-validator field of a service accepting payloads. */
    static final String VALIDATOR_FIELD = "validator";

    private GrpcValidationGroups() {

        // Not instantiable
    }

    /**
     * Returns the expression validating a body, yielding it unchanged.
     *
     * @param  metadata    the entity metadata carrying its declared groups.
     * @param  replacement whether the body replaces a row rather than
     *                     creating one.
     * @param  body        the expression producing the body.
     * @return             the validating expression.
     */
    static CodeBlock validated(final EntityMetadata metadata, final boolean replacement, final CodeBlock body) {

        final List<ClassName> groups;

        final ValidationGroupsConfig declared = metadata.dtoContext().validationGroups();

        if (replacement) {

            groups = WriteValidationGroups.replaceGroups(declared);
        } else {

            groups = WriteValidationGroups.createGroups(declared);
        }
        final List<CodeBlock> arguments = new ArrayList<>(groups.size() + 2);
        arguments.add(CodeBlock.of("$N", VALIDATOR_FIELD));
        arguments.add(body);
        groups.forEach(group -> arguments.add(CodeBlock.of("$T.class", group)));
        return CodeBlock.of("$T.validated($L)", ProcessorClassNames.BEAN_VALIDATION, CodeBlock.join(arguments, ", "));
    }
}
