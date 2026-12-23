package com.educrr06.breakfixapi;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Getter;


@Entity
@Getter 
public class Note{
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String text;

    private String owner;

    public Note() {
    }

    public Note(String text, String owner) {
        this.text = text;
        this.owner = owner;
    }
}