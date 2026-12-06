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
 * Focused annotation-driven example demonstrating subject access and erasure.
 *
 * <p>
 * A {@code @PersonalData(subject = true)} customer publishes
 * {@code GET /privacy/subjects/{id}/export} and {@code POST /privacy/subjects/{id}/erase}; an order
 * holding personal data reaches the subject through its relationship, so both rights span it too.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.security.privacy;

import org.jspecify.annotations.NullMarked;
