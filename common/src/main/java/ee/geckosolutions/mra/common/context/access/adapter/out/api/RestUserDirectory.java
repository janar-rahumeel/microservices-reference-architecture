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
package ee.geckosolutions.mra.common.context.access.adapter.out.api;

import java.util.Optional;
import java.util.UUID;

import ee.geckosolutions.mra.common.context.access.application.port.UserDirectory;
import ee.geckosolutions.mra.common.contract.access.web.dto.UserV1Response;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;

@RequiredArgsConstructor
public class RestUserDirectory implements UserDirectory {

    private final InternalUserV1Client internalUserV1Client;

    @Override
    public Optional<User> findById(UUID id) {
        ResponseEntity<UserV1Response> responseEntity = internalUserV1Client.get(id);
        HttpStatusCode httpStatusCode = responseEntity.getStatusCode();

        if (httpStatusCode.isSameCodeAs(HttpStatus.OK)) {
            return Optional.ofNullable(responseEntity.getBody()).map(this::toUser).or(() -> {
                throw new IllegalStateException("Internal user service returned an empty body for id '%s'".formatted(id));
            });
        }

        if (httpStatusCode.isSameCodeAs(HttpStatus.NOT_FOUND)) {
            return Optional.empty();
        }

        throw new IllegalStateException(
                "Internal user service returned unexpected HTTP status '%s' for id '%s'".formatted(httpStatusCode, id));
    }

    private User toUser(UserV1Response response) {
        return new User("masked", null, AuthorityUtils.createAuthorityList(response.getAuthorities()));
    }

}
