package com.educrr06.breakfixapi.auth;

public record RegisterRequest(String name, String password, String inviterCode) {

}