package com.educrr06.breakfixapi;

import java.util.Optional;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepository extends CrudRepository<User, Long>{
    
    public Optional<User> findByName(String name);

    public Optional<User> findByFriendCode(String friendCode);
    
}
