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
package ee.geckosolutions.mra.common.context.access.application;

import java.util.Optional;
import java.util.UUID;

import ee.geckosolutions.mra.common.context.access.application.exception.AuthenticatedUserNotFoundException;
import ee.geckosolutions.mra.common.context.access.application.port.UserDirectory;
import ee.geckosolutions.mra.common.platform.observation.ApplicationService;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;

import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.User;

@ApplicationService(boundedContext = BoundedContext.ACCESS)
@RequiredArgsConstructor
public class AuthenticationService {

    public static final String USER_CACHE_NAME = "userDetails";

    private final UserDirectory userDirectory;

    @Cacheable(cacheNames = USER_CACHE_NAME, key = "#id")
    public User getUserById(UUID id) throws AuthenticationException {
        Optional<User> user;

        try {
            user = userDirectory.findById(id);
        } catch (RuntimeException e) {
            throw new AuthenticationServiceException("Failed to load user by id: " + id, e);
        }

        return user.orElseThrow(() -> new AuthenticatedUserNotFoundException("User not found by id: " + id));
    }

}
