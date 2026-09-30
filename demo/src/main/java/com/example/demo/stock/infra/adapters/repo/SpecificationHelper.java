package com.example.demo.stock.infra.adapters.repo;

import jakarta.annotation.Nullable;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;


public final class SpecificationHelper {

    private SpecificationHelper() {
    }

    public static <T> Specification<T> include(String property, @Nullable String value) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(value))
                return cb.conjunction();
            String cleaned = value.trim()
                    .replace("\\", "\\\\")
                    .replace("%", "\\%")
                    .replace("_", "\\_").toLowerCase();
            return cb.like(cb.lower(getPath(root, property)), "%" + cleaned+ "%", '\\');
        };
    }
    public static <T> Specification<T> equal(String property, @Nullable Object value) {
        return (root, query, cb) -> {
            if (value == null || (value instanceof String str && !StringUtils.hasText(str))) {
                return cb.conjunction();
            }
            return cb.equal(getPath(root, property), value);
        };
    }

    public static <T, V extends Comparable<? super V>> Specification<T> greaterThanOrEqual(
            String property, @Nullable V value) {
        return (root, query, cb) -> {
            if (value == null)
                return cb.conjunction();
            return cb.greaterThanOrEqualTo(getPath(root, property), value);
        };
    }

    public static <T, V extends Comparable<? super V>> Specification<T> lessThanOrEqual(
            String property, @Nullable V value) {
        return (root, query, cb) -> {
            if (value == null)
                return cb.conjunction();
            return cb.lessThanOrEqualTo(getPath(root, property), value);
        };
    }


    @SuppressWarnings("unchecked")
    private static <T, Y> Path<Y> getPath(Root<T> root, String propertyPath) {
        if (!StringUtils.hasText(propertyPath)) {
            throw new IllegalArgumentException("Property path must not be null or empty");
        }
        String[] parts = propertyPath.split("\\.");
        Path<?> path = root;
        for (String part : parts) {
            path = path.get(part);
        }
        return (Path<Y>) path;
    }
}