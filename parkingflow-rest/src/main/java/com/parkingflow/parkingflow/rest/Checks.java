package com.parkingflow.parkingflow.rest;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

import java.util.Set;
import java.util.stream.Collectors;

/** Input validation helpers (Bean Validation) + query-parameter parsing. */
final class Checks {
    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private Checks() { }

    static void valid(Object bean) {
        if (bean == null) throw ApiException.badRequest("Request body is required");
        Set<ConstraintViolation<Object>> v = VALIDATOR.validate(bean);
        if (!v.isEmpty()) {
            String msg = v.stream().map(ConstraintViolation::getMessage).sorted().collect(Collectors.joining("; "));
            throw ApiException.badRequest(msg);
        }
    }

    static <E extends Enum<E>> E enumParam(Class<E> type, String name, String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Invalid value '" + value + "' for '" + name + "'");
        }
    }
}
