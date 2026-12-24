package com.example.demo.common.exceptions;

import org.springframework.modulith.NamedInterface;

@NamedInterface("exceptions")
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
