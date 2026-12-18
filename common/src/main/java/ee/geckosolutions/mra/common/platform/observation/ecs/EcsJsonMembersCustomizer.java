/*
 * SPDX-License-Identifier: NONE
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 * All rights reserved.
 *
 * This software is the proprietary and confidential property of Gecko Solutions OÜ.
 * Unauthorized copying, redistribution, or modification of this file, in whole or in part,
 * is strictly prohibited without prior written consent from Gecko Solutions OÜ.
 *
 * For licensing information, contact: licensing@geckosolutions.ee
 */
package ee.geckosolutions.mra.common.platform.observation.ecs;

import java.util.Arrays;
import java.util.Set;

import org.springframework.boot.json.JsonWriter;
import org.springframework.boot.logging.structured.StructuredLoggingJsonMembersCustomizer;

public class EcsJsonMembersCustomizer implements StructuredLoggingJsonMembersCustomizer<Object> {

    static final String MULTI_VALUE_SEPARATOR = ",";

    private static final Set<String> MULTI_VALUED_FIELDS = Set.of("user.roles");

    @Override
    public void customize(JsonWriter.Members<Object> members) {
        members.applyingValueProcessor((path, value) -> {

            if (MULTI_VALUED_FIELDS.contains(path.toUnescapedString()) && value instanceof String stringValue) {
                return Arrays.stream(stringValue.split(MULTI_VALUE_SEPARATOR, -1))
                        .map(String::trim)
                        .filter(role -> !role.isEmpty())
                        .toList();
            }

            return value;
        });
    }

}
