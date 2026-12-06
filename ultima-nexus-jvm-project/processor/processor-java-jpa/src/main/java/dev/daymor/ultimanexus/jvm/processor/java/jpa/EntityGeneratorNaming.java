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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;

/**
 * Identity of the class produced by {@link EntityClassGenerator}
 * — target package, simple class name, source type, source
 * kind and the database table name.
 *
 * {@snippet :
 *
 * EntityGeneratorNaming naming = new EntityGeneratorNaming("com.example", "CompanyEntity",
 *     ClassName.get("com.example", "Company"), SourceKind.RECORD, "company");
 * }
 *
 * @param  packageName     the package for the generated class
 * @param  entityClassName the simple name of the generated
 *                         entity class
 * @param  sourceTypeName  the class name of the source type
 * @param  sourceKind      the source kind of the type
 * @param  tableName       the database table name for the
 *                         {@code @Table} annotation
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record EntityGeneratorNaming(
    String packageName, String entityClassName, ClassName sourceTypeName, SourceKind sourceKind, String tableName) {}
