package com.user.security;

public class JwtTokenValidationException extends RuntimeException{

    public JwtTokenValidationException(String message){
        super(message);
    }

    public JwtTokenValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
