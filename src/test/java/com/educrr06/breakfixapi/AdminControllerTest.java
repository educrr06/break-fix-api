package com.educrr06.breakfixapi;

import com.educrr06.breakfixapi.user.UserRepository;
import com.educrr06.breakfixapi.user.User;
import com.educrr06.breakfixapi.note.NoteRepository;
import com.educrr06.breakfixapi.note.Note;
import com.educrr06.breakfixapi.auth.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.http.MediaType;

@SpringBootTest
@AutoConfigureMockMvc
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NoteRepository noteRepository;

    private String bearer(String name) {
        return "Bearer " + jwtService.createToken(name);
    }

    // Function level authorization: a normal user must not be able to delete users
    @Test
    void normalUserCannotDeleteUsers() throws Exception {
        mockMvc.perform(post("/api/register")
                .content("""
                {"name":"victim1","password":"pass"}
                """)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated());
        mockMvc.perform(delete("/api/admin/users/" + userRepository.findByName("victim1").get().getId())
                .header("Authorization", bearer("alice")))
                .andExpect(status().isNotFound());
        assertTrue(userRepository.findByName("victim1").isPresent());
    }

    @Test
    void deletingAUserAlsoDeletesTheirNotes() throws Exception {
        userRepository.save(new User("admin", "pass", true));
        mockMvc.perform(post("/api/register")
                .content("""
                {"name":"victim2","password":"pass"}
                """)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated());
        
        Note note = noteRepository.save(new Note("note1",userRepository.findByName("victim2").get()));
        mockMvc.perform(delete("/api/admin/users/" + userRepository.findByName("victim2").get().getId())
                .header("Authorization", bearer("admin")))
                .andExpect(status().isNoContent());
        assertTrue(userRepository.findByName("victim2").isEmpty());
        assertTrue(noteRepository.findById(note.getId()).isEmpty());
    }
}