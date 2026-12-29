package com.educrr06.breakfixapi;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import jakarta.persistence.EntityManager;

@RestController
@RequestMapping("/api/notes")
public class NoteController {
    private final NoteRepository noteRepository;
    private final EntityManager entityManager;
    private final JwtService jwtService;
    private final List<String> allowedList;
    private final String oldNotesUrl;
    private final RestClient restClient;
    

    public NoteController(NoteRepository noteRepository, EntityManager entityManager
                            , JwtService jwtservice, @Value("${preview.allowed-hosts}") List<String> allowedList,
                             @Value("${oldnotes.url}") String oldNotesUrl) {
        this.noteRepository = noteRepository;
        this.entityManager = entityManager;
        this.jwtService = jwtservice;
        this.allowedList = allowedList;
        this.oldNotesUrl = oldNotesUrl;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @GetMapping("/{id}")
    public Note getNote(@PathVariable Long id, @RequestHeader("Authorization")String authorization){
        String user = jwtService.readToken(authorization.substring(7)); 
        return noteRepository.findByIdAndOwner(id,user)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @GetMapping("/search")
    public List<Note> getNotes(@RequestParam("q")String q, @RequestHeader("Authorization")String authorization){
        String user = jwtService.readToken(authorization.substring(7)); 
        String sql = "SELECT * FROM note WHERE owner = :owner AND text LIKE :q";
        return entityManager.createNativeQuery(sql, Note.class)
        .setParameter("owner", user)
        .setParameter("q", "%" + q + "%")
        .getResultList();
    }

    @GetMapping("/preview")
    public String previewUrl(@RequestParam("url")String url, @RequestHeader("Authorization")String authorization){
        jwtService.readToken(authorization.substring(7));
        if(!allowedList.contains(URI.create(url).getHost())){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        return restClient.get().uri(url).retrieve().body(String.class);
    }

    @Transactional
    @PostMapping("/import")
    @ResponseStatus(HttpStatus.CREATED)
    public void importNotes(@RequestHeader("Authorization")String authorization){
        String userName = jwtService.readToken(authorization.substring(7));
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
}