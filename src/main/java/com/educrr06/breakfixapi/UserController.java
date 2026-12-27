package com.educrr06.breakfixapi;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class UserController {
    
    private final UserRepository userRepository;

    private final JwtService jwtService;

    public UserController(UserRepository userRepository, JwtService jwtService) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
    }
    
    @GetMapping("/me")
    public StatsResponse getMe(@RequestHeader("Authorization")String authorization){
        String userName = jwtService.readToken(authorization.substring(7));
        User user = userRepository.findByName(userName).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new StatsResponse(user.getName(), user.getFriendCode(), user.getCredits(), user.getInvitationsLeft());
    }
}
