package com.educrr06.breakfixapi.user;

import java.util.UUID;

import jakarta.persistence.CheckConstraint;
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

    private static final int MAX_INVITES = 3;

    private static final int CREDITS_PER_INVITE = 10;

    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String name;

    @Column(nullable = false)@Setter
    private String passwordHash;

    @Column(unique = true, nullable = false)
    private String friendCode;

    @Column(check = @CheckConstraint(constraint = "invited_friends <= " + MAX_INVITES))
    private int invitedFriends;
    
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

    public void rewardInvite() {
        this.invitedFriends += 1;
        this.credits += CREDITS_PER_INVITE;
    }

    public boolean canInvite() {
        return this.invitedFriends < MAX_INVITES;
    }

    public int getInvitationsLeft() {
        return MAX_INVITES - this.invitedFriends;
    }
}