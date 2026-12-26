package com.educrr06.breakfixapi;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.transaction.annotation.Transactional;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final NoteRepository noteRepository;
    private final UserRepository userRepository;
    private final AdminService adminService;

    public AdminController(NoteRepository noteRepository, UserRepository userRepository, AdminService adminService) {
        this.noteRepository = noteRepository;
        this.userRepository = userRepository;
        this.adminService = adminService;
    }

    @GetMapping("/notes")
    public Iterable<Note> getNotes(@RequestHeader("Authorization")String authorization){
        adminService.requireAdmin(authorization);
        return noteRepository.findAll();
    }

    @DeleteMapping("/users/{id}")@ResponseStatus(HttpStatus.NO_CONTENT)@Transactional
    public void deleteUser(@PathVariable Long id, @RequestHeader("Authorization")String authorization){
        adminService.requireAdmin(authorization);
        User userDelete = userRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        userRepository.delete(userDelete);
        noteRepository.deleteByOwner(userDelete.getName());
    }
}
