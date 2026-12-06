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
 * Focused annotation-driven example demonstrating row-level ownership.
 *
 * <p>
 * Each {@code @OwnedBy} entity shows every generated read and write narrowed to the rows the
 * authenticated subject owns, with a nullable owner marking the shared rows an administrator curates.
 * The same declaration is enforced on every relational store: {@code Note} and {@code Reminder} are
 * stored with JPA, {@code Bookmark} with Spring Data JDBC and {@code Checklist} with jOOQ.
 * </p>
 *
 * <p>
 * {@code Manual} (JPA) and {@code Brochure} (jOOQ) also carry {@code @StoreFile} attachments: erasing an owner
 * removes the files of the owner's rows with the rows themselves.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import org.jspecify.annotations.NullMarked;
