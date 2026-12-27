package com.educrr06.breakfixapi;


import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final LoginAttemptService loginAttemptService;


    public AuthController(UserRepository userRepository, JwtService jwtService, LoginAttemptService loginAttemptService) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.loginAttemptService = loginAttemptService;
    }

    @PostMapping("/login")
    public String loginUser(@RequestBody LoginRequest loginRequest,HttpServletRequest request){
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        User user = userRepository.findByName(loginRequest.name())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        
        if(loginAttemptService.isBlocked(user.getName(), request.getRemoteAddr())){
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }
        if (encoder.matches(loginRequest.password(), user.getPasswordHash())) {
            loginAttemptService.resetAttempts(user.getName(),request.getRemoteAddr());
            return jwtService.createToken(loginRequest.name());
        }
        loginAttemptService.recordLoginAttempt(user.getName(),request.getRemoteAddr());
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }

    @Transactional
    @PostMapping("/register")@ResponseStatus(HttpStatus.CREATED)
    public void registerUser(@RequestBody RegisterRequest registerRequest){
        User friendCodeUser = null;
        if(userRepository.findByName(registerRequest.name()).isPresent()){
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        if(registerRequest.inviterCode() != null){
            friendCodeUser = userRepository.findByFriendCode(registerRequest.inviterCode())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid inviter code"));
            if(!friendCodeUser.canInvite()){
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Inviter has reached the maximum number of invites");
            }
        }
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String passwordHash = encoder.encode(registerRequest.password());
        User user = new User(registerRequest.name(), passwordHash);
        userRepository.save(user);

        if(friendCodeUser != null ){
            friendCodeUser.rewardInvite();
        }
    }
    
}
