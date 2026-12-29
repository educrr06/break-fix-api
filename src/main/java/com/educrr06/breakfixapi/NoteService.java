package com.educrr06.breakfixapi;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import jakarta.persistence.EntityManager;

@Service
public class NoteService {

    private final NoteRepository noteRepository;
    private final EntityManager entityManager;
    private final RestClient restClient;
    private final List<String> allowedList;
    private final String oldNotesUrl;


    public NoteService(NoteRepository noteRepository,EntityManager entityManager,@Value("${preview.allowed-hosts}") List<String> allowedList,
                            @Value("${oldnotes.url}") String oldNotesUrl) {
        this.noteRepository = noteRepository;
        this.entityManager = entityManager;
        this.allowedList = allowedList;
        this.oldNotesUrl = oldNotesUrl;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }
    
        @Transactional(readOnly = true)
    public Note getNote(Long id, String userName){
        return noteRepository.findByIdAndOwner(id,userName)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
    
    @Transactional(readOnly = true)
    public List<Note> getNotes(String userName, String query){
        String sql = "SELECT * FROM note WHERE owner = :owner AND text LIKE :q";
        return entityManager.createNativeQuery(sql, Note.class)
            .setParameter("owner", userName)
            .setParameter("q", "%" + query + "%")
            .getResultList();
    }

    public String previewUrl(String url){
        if(!allowedList.contains(URI.create(url).getHost())){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return restClient.get().uri(url).retrieve().body(String.class);
    }

    @Transactional
    public void importNotes(String userName){
        ImportedNote[] notes;
        try {
            notes = restClient.get().uri(oldNotesUrl).retrieve().body(ImportedNote[].class);
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Failed to fetch notes from oldnotes service");
        }
        if(notes == null){
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "No notes found from oldnotes service");
        }
        for(ImportedNote note : notes){
            if(note == null || note.text() == null || note.text().isBlank() || note.text().length() > 255){
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid note from oldnotes service");
            }
            noteRepository.save(new Note(note.text(), userName));
        }   
    }

    @Transactional(readOnly = true)
    public Iterable<Note> getAllNotes(){
        return noteRepository.findAll();
    }

    @Transactional
    public void deleteNotesByOwner(String userName){
        noteRepository.deleteByOwner(userName);
    }
}
