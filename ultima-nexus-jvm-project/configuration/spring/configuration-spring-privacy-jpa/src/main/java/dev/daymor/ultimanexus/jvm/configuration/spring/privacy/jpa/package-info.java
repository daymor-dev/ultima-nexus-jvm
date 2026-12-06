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
 * Relational data-privacy wiring.
 *
 * <p>
 * Publishes the relational privacy beans: the per-subject key store a
 * crypto-shred destroys keys through, the AES-GCM cipher those keys protect
 * fields with, the audit-trail eraser, and the initializer provisioning the
 * key table at startup — each conditional on the application actually
 * defining a data source.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.privacy.jpa;

import org.jspecify.annotations.NullMarked;
