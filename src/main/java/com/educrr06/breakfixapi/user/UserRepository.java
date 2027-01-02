package com.educrr06.breakfixapi.user;

import java.util.Optional;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;

@Repository
public interface UserRepository extends CrudRepository<User, Long>{
    
    public Optional<User> findByName(String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    public Optional<User> findByFriendCode(String friendCode);
    
}
