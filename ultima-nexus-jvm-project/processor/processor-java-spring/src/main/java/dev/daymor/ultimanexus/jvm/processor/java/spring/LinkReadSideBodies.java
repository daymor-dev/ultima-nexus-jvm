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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import com.squareup.javapoet.CodeBlock;

/**
 * The store-specific bodies of a link output port's read side.
 *
 * <p>
 * The three read-side methods have the same signature whichever store
 * backs them — only their bodies differ, so a backend supplies just those
 * and the shared emitter builds the methods around them.
 * </p>
 *
 * {@snippet :
 *
 * LinkReadSideBodies bodies = new LinkReadSideBodies(findLinked, count, exists);
 * }
 *
 * @param  findLinked the paged read of the linked rows.
 * @param  count      the count of linked rows.
 * @param  exists     whether any linked row exists.
 * @author            Malcolm Rozé
 * @see               LinkReadSideEmitter
 * @since             0.9.0
 */
public record LinkReadSideBodies(CodeBlock findLinked, CodeBlock count, CodeBlock exists) {

}
