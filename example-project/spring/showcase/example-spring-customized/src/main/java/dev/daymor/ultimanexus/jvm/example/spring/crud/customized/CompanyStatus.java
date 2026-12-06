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

/**
 * The operational status of a company.
 *
 * <p>
 * Demonstrates automatic {@code @Enumerated(EnumType.STRING)}
 * generation on entity fields whose type is an enum.
 * </p>
 *
 * {@snippet :
 *
 * CompanyStatus status = CompanyStatus.ACTIVE;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum CompanyStatus {

    /** The company is currently active. */
    ACTIVE,

    /** The company is temporarily inactive. */
    INACTIVE,

    /** The company has been permanently closed. */
    CLOSED
}
