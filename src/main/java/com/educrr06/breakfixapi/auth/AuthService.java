package com.educrr06.breakfixapi.auth;

import com.educrr06.breakfixapi.user.UserRepository;
import com.educrr06.breakfixapi.user.User;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final LoginAttemptService loginAttemptService;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, LoginAttemptService loginAttemptService, JwtService jwtService) {
        this.userRepository = userRepository;
        this.loginAttemptService = loginAttemptService;
        this.jwtService = jwtService;
    }

    public String loginUser(LoginRequest loginRequest, String remoteAddr){
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        User user = userRepository.findByName(loginRequest.name())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        
        if(loginAttemptService.isBlocked(user.getName(), remoteAddr)){
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }
        if (encoder.matches(loginRequest.password(), user.getPasswordHash())) {
            loginAttemptService.resetAttempts(user.getName(),remoteAddr);
            return jwtService.createToken(loginRequest.name());
        }
        loginAttemptService.recordLoginAttempt(user.getName(),remoteAddr);
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }

}
