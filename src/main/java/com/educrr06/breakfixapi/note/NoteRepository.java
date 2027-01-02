package com.educrr06.breakfixapi.note;
import com.educrr06.breakfixapi.user.User;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface NoteRepository extends CrudRepository<Note, Long>{
    
    public Optional<Note> findByIdAndOwnerName(Long id, String owner);
    
    public void deleteByOwner(User owner);

    @Query("SELECT n FROM Note n WHERE n.owner.name = :name AND n.text LIKE :text")
    List<Note> searchNotes(@Param("name") String name, @Param("text") String text);
    
}
