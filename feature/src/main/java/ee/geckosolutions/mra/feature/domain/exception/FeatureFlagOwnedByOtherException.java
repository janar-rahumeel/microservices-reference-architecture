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
package ee.geckosolutions.mra.feature.domain.exception;

import ee.geckosolutions.mra.common.domain.exception.AbstractDomainException;
import ee.geckosolutions.mra.common.domain.exception.DomainExceptionType;

public class FeatureFlagOwnedByOtherException extends AbstractDomainException {

    public FeatureFlagOwnedByOtherException(String name, String service) {
        super(DomainExceptionType.INVARIANT_VIOLATION,
              "feature-flag.business.owned-by-other",
              "Feature flag %s is owned by another service than %s".formatted(name, service));
    }

}
