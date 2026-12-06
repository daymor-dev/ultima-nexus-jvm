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
 * Plain JPA 3.2 emission helpers for the Ultima Nexus entity
 * generator.
 *
 * <p>
 * This package owns every {@code jakarta.persistence.*} annotation
 * emitted on generated entities ({@code @Entity}, {@code @Table},
 * {@code @Id}, {@code @GeneratedValue}, {@code @Column},
 * {@code @Version}, {@code @Inheritance}, {@code @SecondaryTable},
 * {@code @Embeddable}, {@code @EmbeddedId},
 * {@code @ElementCollection}, {@code @ManyToOne} /
 * {@code @OneToMany} / etc., {@code @Index},
 * {@code @UniqueConstraint}, {@code @CheckConstraint}) plus the
 * {@link dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension}
 * entry point that contributes these annotations to the shared
 * generator pipeline.
 * </p>
 *
 * <p>
 * Hibernate-, Hypersistence- or Spring-Data-specific annotations
 * live in sibling modules ({@code processor-java-hibernate},
 * {@code processor-java-spring}) and contribute through the SPI.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import org.jspecify.annotations.NullMarked;
