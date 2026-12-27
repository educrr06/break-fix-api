package com.educrr06.breakfixapi;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;


@Entity
@Getter 
@Table(name = "Users")
public class User{
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String name;

    @Column(nullable = false)@Setter
    private String passwordHash;

    @Column(unique = true, nullable = false)
    private String friendCode;

    private int credits;

    private boolean admin;

    public User() {
    }

    public User(String name, String passwordHash, boolean admin) {
        this.name = name;
        this.passwordHash = passwordHash;
        this.admin = admin;
        this.friendCode = UUID.randomUUID().toString();
    }

    public User(String name, String passwordHash) {
        this.name = name;
        this.passwordHash = passwordHash;
        this.friendCode = UUID.randomUUID().toString();
    }

    public void addCredits() {
        int amount = 10;
        this.credits += amount;
    }
}