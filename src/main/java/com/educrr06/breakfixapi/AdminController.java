package com.educrr06.breakfixapi;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final NoteRepository noteRepository;
    private final JwtService jwtService;
    private final UserRepository userRepository;

    public AdminController(NoteRepository noteRepository, JwtService jwtService, UserRepository userRepository) {
        this.noteRepository = noteRepository;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @GetMapping("/notes")
    public Iterable<Note> getNotes(@RequestHeader("Authorization")String authorization){
        String userName = jwtService.readToken(authorization.substring(7));
        User user = userRepository.findByName(userName).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if(!user.isAdmin()){
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return noteRepository.findAll();
    }
}
