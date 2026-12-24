package com.example.demo.common.exceptions;

import org.springframework.modulith.NamedInterface;

@NamedInterface("exceptions")
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
