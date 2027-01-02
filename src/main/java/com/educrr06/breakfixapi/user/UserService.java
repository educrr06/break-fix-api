package com.educrr06.breakfixapi.user;

import com.educrr06.breakfixapi.auth.RegisterRequest;
import com.educrr06.breakfixapi.exceptions.InvalidInvitationException;
import com.educrr06.breakfixapi.exceptions.ResourceNotFoundException;
import com.educrr06.breakfixapi.exceptions.UserAlreadyExistsException;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;    

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }
    
    private String encodePassword(String password) {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        return encoder.encode(password);
    }

    @Transactional
    public void registerUser(RegisterRequest registerRequest) {
        User friendCodeUser = null;
        if(userRepository.findByName(registerRequest.name()).isPresent()){
            throw new UserAlreadyExistsException("User already exists");
        }
        if(registerRequest.inviterCode() != null){
            friendCodeUser = userRepository.findByFriendCode(registerRequest.inviterCode())
                .orElseThrow(() -> new InvalidInvitationException("Invalid inviter code"));
            if(!friendCodeUser.canInvite()){
                throw new InvalidInvitationException("Inviter has reached the maximum number of invites");
            }
        }
        String passwordHash = encodePassword(registerRequest.password());

        User user = new User(registerRequest.name(), passwordHash);
        userRepository.save(user);

        if(friendCodeUser != null ){
            friendCodeUser.rewardInvite();
        }
    }

    @Transactional(readOnly = true)
    public StatsResponse getMe(String userName){
        User user = getUserByName(userName);
        return new StatsResponse(user.getName(), user.getFriendCode(), user.getCredits(), user.getInvitationsLeft());
    }

    @Transactional(readOnly = true)
    public User getUserByName(String userName){
        return userRepository.findByName(userName).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
    
}
