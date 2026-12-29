package com.example.demo.stock.infra.annotations;

import org.springframework.core.annotation.AliasFor;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;

import java.lang.annotation.*;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Retryable
public @interface Retry {

    @AliasFor(annotation = Retryable.class, attribute = "retryFor")
    Class<? extends Throwable>[] forErrors();

    @AliasFor(annotation = Retryable.class, attribute = "maxAttempts")
    int maxAttempts() default 4;

    @AliasFor(annotation = Retryable.class, attribute = "backoff")
    Backoff backoff() default @Backoff(delay = 100, multiplier = 2.0, random = true);
}
