package com.loyaltyhub.commons.web;

public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, String id) {
        super("%s '%s' não encontrado(a)".formatted(resource, id));
    }
}
