package com.educrr06.breakfixapi;

import com.educrr06.breakfixapi.user.UserRepository;
import com.educrr06.breakfixapi.user.User;
import com.educrr06.breakfixapi.auth.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.web.servlet.ResultActions;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    private String bearer(String name) {
        return "Bearer " + jwtService.createToken(name);
    }
    // Mass assignment: a new user must not be able to make themselves an admin
    @Test
    void cannotRegisterAsAdmin() throws Exception {
        mockMvc.perform(post("/api/register")
                .content("""
                {"admin":true,"name":"charles","password":"1234C","passwordHash":"1234C"}
                """)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/admin/notes")
                .header("Authorization", bearer("charles")))
                .andExpect(status().isNotFound());
    }
    // Mass assignment: registration must not overwrite an existing user
    @Test
    void cannotOverwriteExistingUser() throws Exception {
        // The vulnerable version read passwordHash and the fixed one reads password.
        // Sending both makes this test fail on the old code because the attack works,
        // not because of a null password.
        mockMvc.perform(post("/api/register")
                .content("""
                {"id":2,"name":"bob","password":"1234C","passwordHash":"1234C"}
                """)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/login")
                .content("""
                {"name":"bob","password":"1234C"}
                """)
                .contentType(MediaType.APPLICATION_JSON))                
                .andExpect(status().isUnauthorized());
    }
    // Rate limiting: too many failed logins must be blocked to stop brute force
    @Test
    void loginIsRateLimitedAfterTooManyFailures() throws Exception {
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/login")
                .content("""
                {"name":"alice","password":"wrong"}
                """)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/login")
                .content("""
                {"name":"alice","password":"wrong"}
                """)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isTooManyRequests());
    }

        
    // Business flow abuse: a user must only be rewarded for a limited number of invites
    @Test
    void inviterIsOnlyRewardedForThreeFriends() throws Exception {
        userRepository.save(new User("inviter", "pass"));
        String inviterCode = userRepository.findByName("inviter").get().getFriendCode();

        for (int i = 1; i <= 3; i++) {
            registerFriend("friend" + i, inviterCode)
                    .andExpect(status().isCreated());
        }
        registerFriend("friend4", inviterCode)
                .andExpect(status().isBadRequest());

        // Read the user again: the first object does not see the new credits
        assertEquals(30, userRepository.findByName("inviter").get().getCredits());
        assertTrue(userRepository.findByName("friend4").isEmpty());
    }

    private ResultActions registerFriend(String name, String inviterCode) throws Exception {
        return mockMvc.perform(post("/api/register")
                .content("""
                {"name":"%s","password":"pass","inviterCode":"%s"}
                """.formatted(name, inviterCode))
                .contentType(MediaType.APPLICATION_JSON));
    }

}