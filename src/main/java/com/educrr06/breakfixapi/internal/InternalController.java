package com.educrr06.breakfixapi.internal;

import com.educrr06.breakfixapi.note.NoteService;
import com.educrr06.breakfixapi.note.NoteResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/internal")
public class InternalController {
    private final NoteService noteService;

    public InternalController(NoteService noteService) {
        this.noteService = noteService;
    }

    @GetMapping("/notes")
    public Iterable<NoteResponse> getInternalNotes(HttpServletRequest request){
        if(request.getRemoteAddr().equals(request.getLocalAddr())){
            return noteService.getAllNotes();
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
