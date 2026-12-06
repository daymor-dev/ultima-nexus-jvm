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
 * Runs the two-subject contract of an entity owned through its parent against
 * {@link ChecklistItem}, stored with jOOQ beneath a {@link Checklist}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChecklistItemOwnershipFT extends AbstractThroughBodyOwnership {

    @Override
    String parents() {

        return "/api/checklists";
    }

    @Override
    String children() {

        return "/api/checklist-items";
    }

    @Override
    String parentBody(final String title, final boolean published) {

        return "{\"title\":\"%s\",\"published\":%s}".formatted(title, published);
    }

    @Override
    String childBody(final String text, final String parentId) {

        return "{\"text\":\"%s\",\"checklist\":{\"id\":\"%s\"}}".formatted(text, parentId);
    }

    @Override
    String replacement(final String id, final String text, final String parentId) {

        return "{\"id\":\"%s\",\"text\":\"%s\",\"checklist\":{\"id\":\"%s\"}}".formatted(id, text, parentId);
    }
}
