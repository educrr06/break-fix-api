package com.educrr06.breakfixapi.note;


import com.educrr06.breakfixapi.auth.JwtService;
import java.util.List;

import org.springframework.http.HttpStatus;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;



@RestController
@RequestMapping("/api/notes")
public class NoteController {
    private final JwtService jwtService;
    private final NoteService noteService;
    

    public NoteController(NoteService noteService, JwtService jwtservice) {
        this.noteService = noteService;
        this.jwtService = jwtservice;
    }

    @GetMapping("/{id}")
    public NoteResponse getNote(@PathVariable Long id, @RequestHeader("Authorization")String authorization){
        String username = jwtService.getUserNameFromAuthorization(authorization);
        return noteService.getNote(id, username);
    }

    @GetMapping("/search")
    public List<NoteResponse> getNotes(@RequestParam("q")String q, @RequestHeader("Authorization")String authorization){
        String user = jwtService.getUserNameFromAuthorization(authorization);
        return noteService.getNotes(user, q);
    }

    @GetMapping("/preview")
    public String previewUrl(@RequestParam("url")String url, @RequestHeader("Authorization")String authorization){
        jwtService.getUserNameFromAuthorization(authorization);
        return noteService.previewUrl(url);
    }

    @PostMapping("/import")
    @ResponseStatus(HttpStatus.CREATED)
    public void importNotes(@RequestHeader("Authorization")String authorization){
        String userName = jwtService.getUserNameFromAuthorization(authorization);
        noteService.importNotes(userName);
    }
}