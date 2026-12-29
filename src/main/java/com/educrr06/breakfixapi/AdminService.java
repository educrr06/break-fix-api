package com.educrr06.breakfixapi;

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

    public Iterable<Note> getNotes(String userName){
        requireAdmin(userName);
        return noteService.getAllNotes();
    }

    @Transactional
    public void deleteUser(Long id, String userName){
        requireAdmin(userName);
        User userDelete = userRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        userRepository.delete(userDelete);
        noteService.deleteNotesByOwner(userDelete.getName());
    }

    
}
