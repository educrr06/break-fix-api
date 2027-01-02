package com.educrr06.breakfixapi.user;

import com.educrr06.breakfixapi.auth.JwtService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class UserController {
    
    private final UserService userService;

    private final JwtService jwtService;

    public UserController(UserService userService, JwtService jwtService) {
        this.userService = userService;
        this.jwtService = jwtService;
    }
    
    @GetMapping("/me")
    public StatsResponse getMe(@RequestHeader("Authorization")String authorization){
        String username = jwtService.getUserNameFromAuthorization(authorization);
        return userService.getMe(username);
        
    }
}
