package com.educrr06.breakfixapi;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/internal")
public class InternalController {
    private final NoteRepository noteRepository;

    public InternalController(NoteRepository noteRepository) {
        this.noteRepository = noteRepository;
    }

    @GetMapping("/notes")
    public Iterable<Note> getInternalNotes(HttpServletRequest request){
        if(request.getRemoteAddr().equals(request.getLocalAddr())){
            return noteRepository.findAll();
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
