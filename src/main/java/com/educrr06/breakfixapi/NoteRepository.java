package com.educrr06.breakfixapi;
import java.util.Optional;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NoteRepository extends CrudRepository<Note, Long>{
    
    public Optional<Note> findByIdAndOwner(Long id, String owner);
    
    public void deleteByOwner(String owner);
}
