package com.educrr06.breakfixapi.auth;


import com.educrr06.breakfixapi.user.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService authService;
    private final UserService userService;



    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
    }

    @PostMapping("/login")
    public String loginUser(@RequestBody LoginRequest loginRequest,HttpServletRequest request){
        return authService.loginUser(loginRequest, request.getRemoteAddr());
    }

    @PostMapping("/register")@ResponseStatus(HttpStatus.CREATED)
    public void registerUser(@RequestBody RegisterRequest registerRequest){
        userService.registerUser(registerRequest);
    }
    
}
