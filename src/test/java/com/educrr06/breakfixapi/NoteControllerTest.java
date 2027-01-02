package com.educrr06.breakfixapi;

import com.educrr06.breakfixapi.auth.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Base64;

@SpringBootTest
@AutoConfigureMockMvc
class NoteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    private String bearer(String name) {
        return "Bearer " + jwtService.createToken(name);
    }

    // a forged token: alice's token with the subject rewritten to bob, same signature
    private String forgedBob() {
        String[] parts = jwtService.createToken("alice").split("\\.");
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"bob\"}".getBytes());
        return "Bearer " + parts[0] + "." + payload + "." + parts[2];
    }
    // Excessive data exposure: a note must not expose its owner's data
    @Test
    void noteOnlyExposesTheOwnerName() throws Exception {
        mockMvc.perform(get("/api/notes/1").header("Authorization", bearer("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owner").value("alice"))
                .andExpect(jsonPath("$.owner.passwordHash").doesNotExist());
        
    }
    // BOLA: users must only be able to read their own notes    
    @Test
    void aliceCannotReadBobsNote() throws Exception {
        mockMvc.perform(get("/api/notes/2").header("Authorization", bearer("alice")))
                .andExpect(status().isNotFound());
    }

    @Test
    void bobCanReadHisOwnNote() throws Exception {
        mockMvc.perform(get("/api/notes/2").header("Authorization", bearer("bob")))
                .andExpect(status().isOk());
    }

    // SQL injection: the search text must never change the query
    @Test
    void searchIsNotVulnerableToSqlInjection() throws Exception {
        mockMvc.perform(get("/api/notes/search")
                        .param("q", "' OR 1=1 -- ")
                        .header("Authorization", bearer("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.owner != 'alice')]").isEmpty());
    }

    @Test
    void aliceCanSearchHerOwnNotes() throws Exception {
        mockMvc.perform(get("/api/notes/search")
                        .param("q", "milk")
                        .header("Authorization", bearer("alice")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    // JWT: a token with a forged subject must be rejected
    @Test
    void forgedTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/notes/4").header("Authorization", forgedBob()))
                .andExpect(status().isUnauthorized());
    }

    // SSRF: the server must only fetch URLs from allowed hosts
    @Test
    void previewIsNotVulnerableToSsrf() throws Exception {
        mockMvc.perform(get("/api/notes/preview")
                        .param("url", "http://localhost:8080/api/internal/notes")
                        .header("Authorization", bearer("alice")))
                .andExpect(status().isBadRequest());
    }

}