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

/**
 * Field-level encryption JPA {@link jakarta.persistence.AttributeConverter}
 * implementations for the Ultima Nexus JVM framework.
 *
 * <p>
 * Ships AES-GCM converters ({@code EncryptedStringConverter},
 * {@code EncryptedUuidConverter}, {@code EncryptedInstantConverter})
 * that users wire via the standard JPA {@code @Convert} annotation
 * on record components. The annotation processor preserves
 * {@code @Convert} verbatim on the generated entity field (see
 * task 1.18 — passthrough contract).
 * </p>
 *
 * <p>
 * The encryption key is sourced from the Spring environment
 * through {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.crypto.CryptoKeyHolder}
 * — JPA instantiates converters reflectively and cannot receive
 * Spring injection, so a static holder bridges the two worlds. A
 * Spring {@code @Configuration} bean initialises the holder at
 * startup from {@code application.properties} / Vault / AWS KMS.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.crypto;

import org.jspecify.annotations.NullMarked;
