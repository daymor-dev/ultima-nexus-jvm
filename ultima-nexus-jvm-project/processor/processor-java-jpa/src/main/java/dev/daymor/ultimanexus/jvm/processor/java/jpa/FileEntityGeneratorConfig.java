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

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;

/**
 * Configuration record for {@link FileEntityClassGenerator}.
 *
 * <p>
 * The {@code identityMethodBuilder} drives the generated file-metadata
 * entity's {@code equals} / {@code hashCode} / {@code compareTo} methods so
 * that proxy-aware identity is applied consistently with the rest of the
 * framework's generated entities.
 * </p>
 *
 * {@snippet :
 *
 * var config = new FileEntityGeneratorConfig("com.example", "Invoice", TypeName.get(UUID.class), "invoice_file",
 *     "com.example.Processor", identityMethodBuilder, false);
 * }
 *
 * @param  packageName           the package for the generated entity.
 * @param  entitySimpleName      the owning entity's simple name (the
 *                               generated entity is {@code {name}FileEntity}).
 * @param  ownerIdType           the owning entity's boxed id type.
 * @param  tableName             the database table name for the file
 *                               metadata.
 * @param  processorName         the processor name for {@code @Generated}.
 * @param  identityMethodBuilder the identity-method builder used for the
 *                               generated entity's identity methods.
 * @param  contentHash           whether the attachment identifies files by the checksum of their bytes, so the
 *                               row carries a nullable {@code content_hash} column.
 * @author                       Malcolm Rozé
 * @since                        0.9.0
 */
public record FileEntityGeneratorConfig(
    String packageName, String entitySimpleName, TypeName ownerIdType, String tableName, String processorName,
    AbstractIdentityMethodBuilder identityMethodBuilder, boolean contentHash) {}
