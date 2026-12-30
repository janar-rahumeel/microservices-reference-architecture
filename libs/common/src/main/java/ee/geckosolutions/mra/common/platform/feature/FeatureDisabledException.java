/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ee.geckosolutions.mra.common.platform.feature;

import ee.geckosolutions.mra.common.platform.exception.AbstractApplicationException;
import ee.geckosolutions.mra.common.platform.exception.ApplicationExceptionType;

import lombok.Getter;
import org.togglz.core.Feature;

@Getter
public class FeatureDisabledException extends AbstractApplicationException {

    private final transient Feature feature;

    public FeatureDisabledException(Feature feature) {
        super(ApplicationExceptionType.FEATURE_DISABLED,
              "general.technical.feature-disabled",
              "This functionality is not currently enabled");
        this.feature = feature;
    }

}
