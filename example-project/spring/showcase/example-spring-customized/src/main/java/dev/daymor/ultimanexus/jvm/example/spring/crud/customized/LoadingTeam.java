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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;

/**
 * The target side of a message-driven many-to-many link. A {@link DriverCrew}
 * is linked to and unlinked from a {@code LoadingTeam} entirely by inbound
 * broker messages; the loadingTeam itself is created the same way, so it too
 * carries {@link ExposeMessaging} and the link join references it as a
 * persisted target.
 *
 * {@snippet :
 *
 * LoadingTeam loadingTeam = LoadingTeam.builder().name("alpha").build();
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The loadingTeam name.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeMessaging(destination = "loadingTeam")
public record LoadingTeam(@Nullable UUID id, String name) {

}
