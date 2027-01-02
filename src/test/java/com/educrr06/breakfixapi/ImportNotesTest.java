package com.educrr06.breakfixapi;

import com.educrr06.breakfixapi.auth.JwtService;
import java.net.InetSocketAddress;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.sun.net.httpserver.HttpServer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ImportNotesTest {

    private static HttpServer oldNotes;
    private static String oldNotesResponse;

    // starts a fake OldNotes on a free port and points oldnotes.url to it
    @DynamicPropertySource
    static void startOldNotes(DynamicPropertyRegistry registry) throws Exception {
        oldNotes = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        oldNotes.createContext("/notes.json", exchange -> {
            byte[] body = oldNotesResponse.getBytes();
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        oldNotes.start();
        registry.add("oldnotes.url",
                () -> "http://localhost:" + oldNotes.getAddress().getPort() + "/notes.json");
    }

    @AfterAll
    static void stopOldNotes() {
        oldNotes.stop(0);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    private String bearer(String name) {
        return "Bearer " + jwtService.createToken(name);
    }

    private String notesOf(String name) throws Exception {
        return mockMvc.perform(get("/api/notes/search?q=").header("Authorization", bearer(name)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    // the id and the owner sent by OldNotes must be ignored
    @Test
    void importCannotOverwriteOtherUsersNotes() throws Exception {
        oldNotesResponse = """
                [
                    { "id": 2, "text": "THIS NOTE WAS OVERWRITTEN BY OLDNOTES", "owner": "alice" },
                    { "text": "Rent a car", "owner": "alice" }
                ]
                """;
        String before = notesOf("bob");

        mockMvc.perform(post("/api/notes/import").header("Authorization", bearer("alice")))
                .andExpect(status().isCreated());

        assertEquals(before, notesOf("bob"));
    }

    // the valid note goes first: without a rollback it would stay saved
    @Test
    void oneInvalidNoteRejectsTheWholeImport() throws Exception {
        oldNotesResponse = """
                [
                    { "text": "Rent a car" },
                    { "text": "" }
                ]
                """;
        String before = notesOf("alice");

        mockMvc.perform(post("/api/notes/import").header("Authorization", bearer("alice")))
                .andExpect(status().isBadGateway());

        assertEquals(before, notesOf("alice"));
    }

    @Test
    void brokenResponseReturnsBadGateway() throws Exception {
        oldNotesResponse = "this is not JSON";

        mockMvc.perform(post("/api/notes/import").header("Authorization", bearer("alice")))
                .andExpect(status().isBadGateway());
    }
}