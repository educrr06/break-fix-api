package com.educrr06.breakfixapi;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;

@Service
public class JwtService {
    private final Algorithm algorithm;

    public JwtService(@Value("${jwt.secret}") String secret) {
        this.algorithm = Algorithm.HMAC256(secret);
    }

    public String createToken(String name){
        return JWT.create().withSubject(name).sign(algorithm);
    }

    public String readToken(String token){
        return JWT.decode(token).getSubject();
    }
}
