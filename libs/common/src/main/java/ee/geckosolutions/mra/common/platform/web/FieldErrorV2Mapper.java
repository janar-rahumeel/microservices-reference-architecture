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
package ee.geckosolutions.mra.common.platform.web;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import jakarta.validation.ConstraintViolation;

import ee.geckosolutions.mra.common.platform.web.dto.FieldErrorV2;

import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

final class FieldErrorV2Mapper {

    private static final String CODE_PREFIX = "validation.";
    private static final Set<String> IGNORED_CONSTRAINT_ATTRIBUTES = Set.of("message", "groups", "payload");

    private FieldErrorV2Mapper() {
    }

    static List<FieldErrorV2> map(MethodArgumentNotValidException exception) {
        return map(exception.getBindingResult());
    }

    static List<FieldErrorV2> map(HandlerMethodValidationException exception) {
        return exception.getParameterValidationResults()
                .stream()
                .filter(ParameterErrors.class::isInstance)
                .map(ParameterErrors.class::cast)
                .filter(parameterErrors -> parameterErrors.getMethodParameter().hasParameterAnnotation(RequestBody.class))
                .flatMap(parameterErrors -> map(parameterErrors).stream())
                .toList();
    }

    private static List<FieldErrorV2> map(Errors errors) {
        return errors.getAllErrors().stream().map(FieldErrorV2Mapper::toFieldError).toList();
    }

    private static FieldErrorV2 toFieldError(ObjectError error) {
        String field = error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName();

        if (!error.contains(ConstraintViolation.class)) {
            return new FieldErrorV2(field, CODE_PREFIX + toKebabCase(lastCode(error)), Map.of());
        }

        ConstraintViolation<?> violation = error.unwrap(ConstraintViolation.class);
        String constraint = violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName();
        Map<String, Object> parameters = new TreeMap<>(violation.getConstraintDescriptor().getAttributes());
        parameters.keySet().removeAll(IGNORED_CONSTRAINT_ATTRIBUTES);
        return new FieldErrorV2(field, CODE_PREFIX + toKebabCase(constraint), parameters);
    }

    private static String lastCode(ObjectError error) {
        String[] codes = error.getCodes();
        return codes == null || codes.length == 0 ? "invalid" : codes[codes.length - 1];
    }

    private static String toKebabCase(String code) {
        return code.replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase(Locale.ROOT);
    }

}
