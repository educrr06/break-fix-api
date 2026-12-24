package com.educrr06.breakfixapi;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class NoteControllerTest {

    @Autowired
    private MockMvc mockMvc;


    // BOLA: users must only be able to read their own notes    
    @Test
    void aliceCannotReadBobsNote() throws Exception {
        mockMvc.perform(get("/api/notes/2").header("X-User", "alice"))
                .andExpect(status().isNotFound());
    }

    @Test
    void bobCanReadHisOwnNote() throws Exception {
        mockMvc.perform(get("/api/notes/2").header("X-User", "bob"))
                .andExpect(status().isOk());
    }

    // SQL injection: the search text must never change the query
    @Test
    void searchIsNotVulnerableToSqlInjection() throws Exception {
        mockMvc.perform(get("/api/notes/search")
                        .param("q", "' OR 1=1 -- ")
                        .header("X-User", "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.owner != 'alice')]").isEmpty());
    }

    @Test
    void aliceCanSearchHerOwnNotes() throws Exception {
        mockMvc.perform(get("/api/notes/search")
                        .param("q", "milk")
                        .header("X-User", "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }
}