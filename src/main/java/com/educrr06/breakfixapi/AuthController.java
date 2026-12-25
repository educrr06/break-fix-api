package com.educrr06.breakfixapi;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final UserRepository userRepository;
    private final JwtService jwtService;


    public AuthController(UserRepository userRepository, JwtService jwtService) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public String loginUser(@RequestBody LoginRequest request){
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        User user = userRepository.findByName(request.name())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        if (encoder.matches(request.password(), user.getPasswordHash())) {
            return jwtService.createToken(request.name());
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }

    @PostMapping("/register")@ResponseStatus(HttpStatus.CREATED)
    public void registerUser(@RequestBody RegisterRequest registerRequest){
        if(userRepository.findByName(registerRequest.name()).isPresent()){
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String passwordHash = encoder.encode(registerRequest.password());
        User user = new User(registerRequest.name(), passwordHash);
        userRepository.save(user);
    }
    
}
