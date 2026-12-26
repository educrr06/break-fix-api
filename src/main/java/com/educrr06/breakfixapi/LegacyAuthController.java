package com.educrr06.breakfixapi;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;


@RestController
@RequestMapping("/api/v1")
public class LegacyAuthController {
    private final UserRepository userRepository;
    private final JwtService jwtService;


    public LegacyAuthController(UserRepository userRepository, JwtService jwtService) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public String loginUser(@RequestBody LoginRequest loginRequest){
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        User user = userRepository.findByName(loginRequest.name())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (encoder.matches(loginRequest.password(), user.getPasswordHash())) {
            return jwtService.createToken(loginRequest.name());
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
    
}
