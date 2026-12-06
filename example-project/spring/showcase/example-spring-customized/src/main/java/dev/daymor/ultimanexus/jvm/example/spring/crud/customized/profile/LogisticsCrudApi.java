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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized.profile;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Observed;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * The logistics team's CRUD profile: one annotation standing for the stack
 * every logistics reference entity shares.
 *
 * <p>
 * It carries the full CRUD stack with filtering and counting, a single DTO,
 * role-based security (anyone signed in as {@code USER} reads, only
 * {@code ADMIN} writes), observability, and the generated test suites. The
 * profile is declared in the application's own package rather than the
 * framework's, and is {@code CLASS}-retained so a module consuming it from this
 * one's jar would still see the framework annotations it carries.
 * </p>
 *
 * {@snippet :
 * @LogisticsCrudApi
 * public record Carrier(@Nullable UUID id, @NotBlank String name, @NotBlank String scac) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Queryable(filterable = true, count = true)
@Secured(readRoles = "USER", writeRoles = "ADMIN")
@Observed
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public @interface LogisticsCrudApi {}
