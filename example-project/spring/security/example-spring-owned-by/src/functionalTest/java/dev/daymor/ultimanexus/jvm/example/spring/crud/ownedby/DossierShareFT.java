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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

/**
 * The read-grant cases on the JPA store.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DossierShareFT extends AbstractReadGrantOwnership {

    @Override
    String rows() {

        return "/api/dossiers";
    }

    @Override
    String shares() {

        return "/api/dossier-shares";
    }

    @Override
    String property() {

        return "dossier";
    }

    @Override
    String children() {

        return "/api/dossier-entries";
    }

    @Override
    boolean separateDto() {

        return true;
    }
}
