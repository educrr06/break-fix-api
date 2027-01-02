package com.educrr06.breakfixapi.admin;

import com.educrr06.breakfixapi.user.UserRepository;
import com.educrr06.breakfixapi.user.User;
import com.educrr06.breakfixapi.note.NoteService;
import com.educrr06.breakfixapi.note.NoteResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminService {
    private final UserRepository userRepository;
    private final NoteService noteService;
    

    public AdminService(UserRepository userRepository, NoteService noteService) {
        this.userRepository = userRepository;
        this.noteService = noteService;
    }
    
    private void requireAdmin(String userName){
        User user = userRepository.findByName(userName).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if(!user.isAdmin()){
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    public Iterable<NoteResponse> getNotes(String userName){
        requireAdmin(userName);
        return noteService.getAllNotes();
    }

    @Transactional
    public void deleteUser(Long id, String userName){
        requireAdmin(userName);
        User userDelete = userRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        noteService.deleteNotesByOwner(userDelete);
        userRepository.delete(userDelete);
    }

    
}
