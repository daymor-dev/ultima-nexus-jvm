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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

/**
 * Resolved seed recipe for the SPLIT-DTO functional suite — the name
 * of a server-owned, read-only field that lives on the response shape
 * but is absent from the request shape.
 *
 * <p>
 * A SPLIT (or SINGLE) DTO topology splits the wire shape into a
 * writable request and a wider response. A field marked
 * {@code @DtoField(readOnly = true)} appears only on the response, so a
 * request that carries it is rejected, and a successful create echoes
 * it back on the response. This plan carries the one read-only field
 * name the generated suite asserts those two contracts against; it is
 * resolved only when the entity is in a SPLIT topology and declares
 * such a field, and is otherwise absent.
 * </p>
 *
 * @param  readOnlyField the server-owned read-only field name
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record SplitDtoPlan(String readOnlyField) {

    /**
     * The JSON path reading the read-only field on the create / GET
     * response body.
     *
     * @return The response JSON path for the read-only field.
     */
    public String responseJsonPath() {

        return "$." + readOnlyField;
    }
}
