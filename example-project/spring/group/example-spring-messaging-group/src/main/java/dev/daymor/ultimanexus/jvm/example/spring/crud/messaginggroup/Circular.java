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

package dev.daymor.ultimanexus.jvm.example.spring.crud.messaginggroup;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;
import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;

/**
 * A circular looked up over messaging by its code.
 *
 * <p>
 * A message-driven entity has no read endpoint, so {@link BusinessKey} gives it the one read a broker can carry as a
 * request and a reply: a {@code LookupRequest} sent to {@code circularFindByBusinessKey-in-0} is answered on
 * {@code circularFindByBusinessKey-out-0} with the circular, or with a not-found reply that does not say whether a
 * circular the caller may not read holds the code. The code is also unique across every circular.
 * </p>
 *
 * {@snippet :
 *
 * // request: {"entityType":"CircularEntity","payload":"{\"code\":\"CIR-7\"}","tenant":null}
 * // reply: {"outcome":"FOUND","entityType":"CircularEntity","payload":"{\"id\":\"...\",\"code\":\"CIR-7\",...}"}
 * }
 *
 * @param  id    The unique identifier.
 * @param  code  The code the circular is looked up by.
 * @param  topic What the circular is about.
 * @author       Malcolm Rozé
 * @see          Bulletin
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeMessaging(destination = "circular")
@GenerateTests
public record Circular(@Nullable UUID id, @BusinessKey String code, String topic) {

}
