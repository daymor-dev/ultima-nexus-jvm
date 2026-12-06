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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RestPathResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Derives an entity's REST path and table name from what the author declared
 * and what the application defaults say.
 *
 * <p>
 * Both fall back through the same two steps — the entity's own value, then the
 * application default, then a name derived from the class — and keeping that
 * order in one place is what stops a generated controller and its generated
 * functional test from disagreeing about the path.
 * </p>
 *
 * {@snippet :
 *
 * String path = ApplicationNaming.restPath("", "Product", "/api");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ApplicationNaming {

    /** The stack trigger whose presence makes an inner type's declared path count. */
    private static final String STACK_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    private ApplicationNaming() {

        // Not instantiable
    }

    /**
     * Returns the REST path the entity's endpoints are mapped under.
     *
     * @param  path        the path the entity declared, possibly empty
     * @param  className   the entity's simple name
     * @param  defaultPath the application-wide path prefix, possibly empty
     * @return             the resolved path
     */
    static String restPath(final String path, final String className, final String defaultPath) {

        if (!path.isEmpty()) {

            return path;
        }
        final String derivedPath = NamingConventions.toRestPath(className);

        if (defaultPath.isEmpty()) {

            return derivedPath;
        }
        return defaultPath + derivedPath;
    }

    /**
     * Returns the REST path an application entity's endpoints are mapped
     * under: the path its {@code @GenerateStack} declares, or the one derived
     * from its name under the application-wide prefix.
     *
     * {@snippet :
     *
     * String path = ApplicationNaming.restPath(innerType, "/api"); // "/api/products" unless one is declared
     * }
     *
     * @param  entity      the application's inner entity type
     * @param  defaultPath the application-wide path prefix, possibly empty
     * @return             the resolved path
     */
    static String restPath(final SourceType entity, final String defaultPath) {

        final String declared;

        if (entity.hasAnnotation(STACK_ANNOTATION)) {

            declared = RestPathResolver.declared(entity).orElse("");
        } else {

            declared = "";
        }
        return restPath(declared, entity.simpleName(), defaultPath);
    }

    /**
     * Returns the property with its relationship pointing at the path the
     * related entity is served under in this application.
     *
     * <p>
     * A relationship resolves its target's path without knowing which
     * application generates it. A target declared inside the same application
     * is mapped under that application's prefix, so its URL is re-resolved here
     * exactly as that entity's own controller mapping is; any other target
     * keeps the path it resolved on its own.
     * </p>
     *
     * {@snippet :
     *
     * PropertyDescriptor resolved = ApplicationNaming.withSiblingTargetPath(property, innerType, "/api", environment);
     * }
     *
     * @param  property    the property to resolve
     * @param  owner       the application entity declaring it
     * @param  defaultPath the application-wide path prefix, possibly empty
     * @param  environment the source environment the target is looked up in
     * @return             the property, re-pointed when its target is a
     *                     sibling application entity
     */
    static PropertyDescriptor withSiblingTargetPath(
        final PropertyDescriptor property, final SourceType owner, final String defaultPath,
        final SourceEnvironment environment) {

        final RelationshipDescriptor relationship = property.relationship();

        if (relationship == null || !areSiblings(relationship.targetSourceType(), owner.className())) {

            return property;
        }
        final String path = environment.findType(relationship.targetSourceType().canonicalName())
            .map(target -> restPath(target, defaultPath))
            .orElse(relationship.targetRestPath());
        return new PropertyDescriptor(property.fieldName(), property.type(), property.annotations(), property.isEnum(),
            property.isEmbeddable(), property.isAutoEmbeddable(), relationship.withTargetRestPath(path));
    }

    private static boolean areSiblings(final ClassName first, final ClassName second) {

        final ClassName enclosing = first.enclosingClassName();
        return enclosing != null && enclosing.equals(second.enclosingClassName());
    }

    /**
     * Returns the table the entity is persisted to.
     *
     * @param  tableName the table the entity declared, possibly empty
     * @param  className the entity's simple name
     * @param  prefix    the application-wide table prefix, possibly empty
     * @return           the resolved table name
     */
    static String tableName(final String tableName, final String className, final String prefix) {

        if (!tableName.isEmpty()) {

            return tableName;
        }
        return prefix + NamingConventions.toSnakeCase(className);
    }
}
