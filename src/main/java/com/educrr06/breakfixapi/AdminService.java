package com.educrr06.breakfixapi;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminService {
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final NoteRepository noteRepository;

    public AdminService(UserRepository userRepository, JwtService jwtService, NoteRepository noteRepository) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.noteRepository = noteRepository;
    }
    
    private void requireAdmin(String authorization){
        String userName = jwtService.readToken(authorization.substring(7));
        User user = userRepository.findByName(userName).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if(!user.isAdmin()){
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    public Iterable<Note> getNotes(String authorization){
        requireAdmin(authorization);
        return noteRepository.findAll();
    }

    @Transactional
    public void deleteUser(Long id, String authorization){
        requireAdmin(authorization);
        User userDelete = userRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        userRepository.delete(userDelete);
        noteRepository.deleteByOwner(userDelete.getName());
    }

    
}
