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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

/**
 * Shared fixture of the {@link ValidationGroupsControllerSupport} tests: entity
 * metadata carrying given validation groups, a synthetic controller builder,
 * and a one-line rendering of the built controller.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class GroupsFixture {

    private GroupsFixture() {

        // Not instantiable
    }

    /**
     * Returns an empty public controller class builder.
     *
     * @return the controller builder
     */
    static TypeSpec.Builder controllerBuilder() {

        return TypeSpec.classBuilder("TestController").addModifiers(Modifier.PUBLIC);
    }

    /**
     * Returns metadata declaring {@code everyWrite} as the groups of every
     * write and no per-operation group.
     *
     * @param  everyWrite the group FQNs of every write
     * @return            the entity metadata
     */
    static EntityMetadata metadataWithGroups(final List<String> everyWrite) {

        return metadata(new ValidationGroupsConfig(everyWrite, List.of(), List.of()));
    }

    /**
     * Returns metadata, with every CRUD operation, declaring {@code groups}.
     *
     * @param  groups the per-operation validation groups
     * @return        the entity metadata
     */
    static EntityMetadata metadata(final ValidationGroupsConfig groups) {

        final DtoConfig dtoConfig = new DtoConfig(DtoConfig.Mode.SPLIT, DtoConfig.UserSuppliedClasses.NONE, groups);
        final DtoContext context = new DtoContext(dtoConfig, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());
        return GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);
    }

    /**
     * Renders the built controller with its whitespace collapsed to single
     * spaces, since JavaPoet wraps a long parameter list at an arbitrary
     * column.
     *
     * @param  builder the controller builder
     * @return         the rendered source on one line
     */
    static String render(final TypeSpec.Builder builder) {

        return JavaFile.builder("com.example", builder.build())
            .skipJavaLangImports(true)
            .build()
            .toString()
            .replaceAll("\\s+", " ");
    }
}
