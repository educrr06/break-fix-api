package com.educrr06.breakfixapi.admin;

import com.educrr06.breakfixapi.note.NoteResponse;
import com.educrr06.breakfixapi.auth.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService adminService;
    private final JwtService jwtService;

    public AdminController(AdminService adminService, JwtService jwtService) {
        this.adminService = adminService;
        this.jwtService = jwtService;
    } 

    @GetMapping("/notes")
    public Iterable<NoteResponse> getNotes(@RequestHeader("Authorization")String authorization){
        String userName = jwtService.getUserNameFromAuthorization(authorization);
        return adminService.getNotes(userName);
    }

    @DeleteMapping("/users/{id}")@ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@PathVariable Long id, @RequestHeader("Authorization")String authorization){
        String userName = jwtService.getUserNameFromAuthorization(authorization);
        adminService.deleteUser(id,userName);
        
    }
}
