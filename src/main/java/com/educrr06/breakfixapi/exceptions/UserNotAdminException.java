package com.educrr06.breakfixapi.exceptions;

public class UserNotAdminException extends RuntimeException {
    public UserNotAdminException(String message) {
        super(message);
    }
    
}
