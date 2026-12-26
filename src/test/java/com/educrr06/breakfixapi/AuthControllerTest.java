package com.educrr06.breakfixapi;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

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

}