package com.educrr06.breakfixapi.auth;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;

@Service
public class LoginAttemptService {
    private final Map<String, LoginAttempt> loginAttempts = new ConcurrentHashMap<>();

    public boolean isBlocked(String name, String ipAddress) {
        String key = name + ":" + ipAddress;
        if(loginAttempts.containsKey(key)){
            LoginAttempt loginAttempt = loginAttempts.get(key);
            if (loginAttempt.getAttempts() >= 5 && loginAttempt.getLastAttempt().plusMinutes(15).isAfter(LocalDateTime.now())) {
                return true;
            }
        }
        return false;
    }
    
    public void recordLoginAttempt(String name, String ipAddress) {
        String key = name + ":" + ipAddress;
        if(loginAttempts.containsKey(key)){
            LoginAttempt loginAttempt = loginAttempts.get(key);
            if(loginAttempt.getLastAttempt().plusMinutes(15).isBefore(LocalDateTime.now())){
                loginAttempts.put(key, new LoginAttempt(1, LocalDateTime.now()));
                return;
            }
            loginAttempt.updateAttempts();
        } else {
            loginAttempts.put(key, new LoginAttempt(1, LocalDateTime.now()));
        }
    }

    public void resetAttempts(String name, String ipAddress) {
        String key = name + ":" + ipAddress;
        loginAttempts.remove(key);
    }
}

