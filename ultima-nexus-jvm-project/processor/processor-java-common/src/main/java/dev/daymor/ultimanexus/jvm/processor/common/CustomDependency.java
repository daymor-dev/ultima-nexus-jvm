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

package dev.daymor.ultimanexus.jvm.processor.common;

import com.squareup.javapoet.TypeName;

/**
 * Describes a custom dependency detected from an abstract getter
 * method on a Tier 1 custom base type.
 *
 * <p>
 * When a custom interface declares an abstract getter (e.g.,
 * {@code DepartmentSearchService getSearchService()}), the code
 * generator adds a private final field, a constructor parameter,
 * and a getter implementation to the generated class.
 * </p>
 *
 * {@snippet :
 *
 * CustomDependency dep
 *     = new CustomDependency(ClassName.get("com.example", "SearchService"), "searchService", "getSearchService");
 * }
 *
 * @param  typeName   the JavaPoet type of the dependency
 * @param  fieldName  the field name (e.g., {@code "searchService"})
 * @param  getterName the getter method name
 *                    (e.g., {@code "getSearchService"})
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record CustomDependency(TypeName typeName, String fieldName, String getterName) {}
