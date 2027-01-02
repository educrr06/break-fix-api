package com.educrr06.breakfixapi.note;



import com.educrr06.breakfixapi.user.User;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;


@Entity
@Getter 
public class Note{
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank @Size(max = 255)
    private String text;

    @NotNull
    @ManyToOne(optional = false)
    private User owner;

    public Note() {
    }

    public Note(String text, User owner) {
        this.text = text;
        this.owner = owner;
    }
}