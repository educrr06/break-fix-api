package com.educrr06.breakfixapi;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;


@Entity
@Getter 
@Table(name = "Users")
public class User{
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String name;

    @Column(nullable = false)
    private String passwordHash;

    private boolean admin;

    public User() {
    }

    public User(String name, String passwordHash, boolean admin) {
        this.name = name;
        this.passwordHash = passwordHash;
        this.admin = admin;
    }
}