package com.educrr06.breakfixapi.admin;

import com.educrr06.breakfixapi.user.UserRepository;
import com.educrr06.breakfixapi.user.User;
import com.educrr06.breakfixapi.note.NoteService;
import com.educrr06.breakfixapi.exceptions.ResourceNotFoundException;
import com.educrr06.breakfixapi.exceptions.UserNotAdminException;
import com.educrr06.breakfixapi.note.NoteResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {
    private final UserRepository userRepository;
    private final NoteService noteService;
    

    public AdminService(UserRepository userRepository, NoteService noteService) {
        this.userRepository = userRepository;
        this.noteService = noteService;
    }
    
    private void requireAdmin(String userName){
        User user = userRepository.findByName(userName).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if(!user.isAdmin()){
            throw new UserNotAdminException("User is not an admin");   
        }
    }

    public Iterable<NoteResponse> getNotes(String userName){
        requireAdmin(userName);
        return noteService.getAllNotes();
    }

    @Transactional
    public void deleteUser(Long id, String userName){
        requireAdmin(userName);
        User userDelete = userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
        noteService.deleteNotesByOwner(userDelete);
        userRepository.delete(userDelete);
    }

    
}
