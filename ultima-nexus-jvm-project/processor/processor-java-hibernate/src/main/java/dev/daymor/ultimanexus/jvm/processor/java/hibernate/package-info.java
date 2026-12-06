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
 * Hibernate contributions to the generated entities.
 *
 * <p>
 * This package registers no annotation processor of its own. It supplies
 * an {@code EntityGenerationExtension} that the one entity processor
 * discovers from the processor path, contributing identity methods aware
 * of Hibernate lazy-loading proxies — the generated {@code equals},
 * {@code hashCode}, and {@code compareTo} resolve the effective class
 * through {@code HibernateProxy.getHibernateLazyInitializer()} before
 * comparison — together with the Hibernate-specific annotations. A second
 * processor for the same trigger would generate every entity twice.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.hibernate;

import org.jspecify.annotations.NullMarked;
