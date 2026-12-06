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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Maps framework interface simple names to CRUD operation names
 * and infers operations from extended interfaces on custom base
 * types.
 *
 * {@snippet :
 *
 * CrudOperationSet ops = InterfaceToOperationMapper.inferFromInterfaces(baseType);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class InterfaceToOperationMapper {

    /** Operation name constant for save. */
    private static final String OP_SAVE = "SAVE";

    /** Operation name constant for find-by-ID. */
    private static final String OP_FIND_BY_ID = "FIND_BY_ID";

    /** Operation name constant for exists-by-ID. */
    private static final String OP_EXISTS_BY_ID = "EXISTS_BY_ID";

    /** Operation name constant for update-by-ID. */
    private static final String OP_UPDATE_BY_ID = "UPDATE_BY_ID";

    /** Operation name constant for patch-by-ID. */
    private static final String OP_PATCH_BY_ID = "PATCH_BY_ID";

    /** Operation name constant for delete-by-ID. */
    private static final String OP_DELETE_BY_ID = "DELETE_BY_ID";

    /**
     * Maps framework interface simple names to CRUD operation
     * names.
     */
    private static final Map<String,
        String> INTERFACE_TO_OPERATION = Map.ofEntries(Map.entry("RepositorySave", OP_SAVE),
            Map.entry("RepositoryFindById", OP_FIND_BY_ID), Map.entry("RepositoryExistsById", OP_EXISTS_BY_ID),
            Map.entry("RepositoryDeleteById", OP_DELETE_BY_ID), Map.entry("OutputPortSave", OP_SAVE),
            Map.entry("OutputPortFindById", OP_FIND_BY_ID), Map.entry("OutputPortExistsById", OP_EXISTS_BY_ID),
            Map.entry("OutputPortUpdateById", OP_UPDATE_BY_ID), Map.entry("OutputPortDeleteById", OP_DELETE_BY_ID),
            Map.entry("ServiceSave", OP_SAVE), Map.entry("ServiceFindById", OP_FIND_BY_ID),
            Map.entry("ServiceExistsById", OP_EXISTS_BY_ID), Map.entry("ServiceUpdateById", OP_UPDATE_BY_ID),
            Map.entry("ServicePatchById", OP_PATCH_BY_ID), Map.entry("ServiceDeleteById", OP_DELETE_BY_ID),
            Map.entry("InputAdapterSave", OP_SAVE), Map.entry("InputAdapterFindById", OP_FIND_BY_ID),
            Map.entry("InputAdapterExistsById", OP_EXISTS_BY_ID), Map.entry("InputAdapterUpdateById", OP_UPDATE_BY_ID),
            Map.entry("InputAdapterPatchById", OP_PATCH_BY_ID), Map.entry("InputAdapterDeleteById", OP_DELETE_BY_ID),
            Map.entry("MvcControllerSave", OP_SAVE), Map.entry("MvcControllerFindById", OP_FIND_BY_ID),
            Map.entry("MvcControllerExistsById", OP_EXISTS_BY_ID),
            Map.entry("MvcControllerUpdateById", OP_UPDATE_BY_ID),
            Map.entry("MvcControllerPatchByIdMultiStrategy", OP_PATCH_BY_ID),
            Map.entry("MvcControllerDeleteById", OP_DELETE_BY_ID));

    private InterfaceToOperationMapper() {}

    /**
     * Infers CRUD operations from the framework interfaces
     * extended by the given base type element.
     *
     * @param  baseType the custom base type to inspect
     * @return          the inferred operation set, or
     *                  {@code null} if no framework
     *                  interfaces are extended
     */
    static @Nullable CrudOperationSet inferFromInterfaces(final SourceType baseType) {

        final List<String> inferred = new ArrayList<>();

        for (final SourceTypeRef superInterface: baseType.interfaces()) {

            final String simpleName = extractSimpleName(superInterface.qualifiedName());
            final String operation = INTERFACE_TO_OPERATION.get(simpleName);

            if (operation != null) {

                inferred.add(operation);
            }
        }

        if (inferred.isEmpty()) {

            return null;
        }
        return CrudOperationSet.of(inferred.toArray(String[]::new));
    }

    /**
     * Checks whether the given method name is a framework-generated
     * getter that should be excluded from custom dependency
     * detection.
     *
     * @param  methodName the method name to check
     * @return            {@code true} if the method is a framework
     *                    getter
     */
    static boolean isFrameworkGetter(final String methodName) {

        return methodName.startsWith("getOutputPort")
            || methodName.startsWith("getInputPort")
            || methodName.startsWith("getInputAdapter")
            || "getModelClass".equals(methodName);
    }

    /**
     * Extracts the simple class name from a possibly parameterized
     * qualified name string.
     *
     * @param  qualifiedName the full type string
     * @return               the simple name
     */
    static String extractSimpleName(final String qualifiedName) {

        final int angleIndex = qualifiedName.indexOf('<');
        final String withoutGenerics;

        if (angleIndex >= 0) {

            withoutGenerics = qualifiedName.substring(0, angleIndex);
        } else {

            withoutGenerics = qualifiedName;
        }

        final int lastDot = withoutGenerics.lastIndexOf('.');

        if (lastDot >= 0) {

            return withoutGenerics.substring(lastDot + 1);
        }
        return withoutGenerics;
    }
}
