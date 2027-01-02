package com.educrr06.breakfixapi.note;

import com.educrr06.breakfixapi.user.UserService;
import com.educrr06.breakfixapi.user.User;
import com.educrr06.breakfixapi.exceptions.ResourceNotFoundException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NoteService {

    private final NoteRepository noteRepository;
    private final RestClient restClient;
    private final List<String> allowedList;
    private final String oldNotesUrl;
    private final UserService userService;


    public NoteService(NoteRepository noteRepository,@Value("${preview.allowed-hosts}") List<String> allowedList,
                            @Value("${oldnotes.url}") String oldNotesUrl,
                            UserService userService) {
        this.noteRepository = noteRepository;
        this.allowedList = allowedList;
        this.oldNotesUrl = oldNotesUrl;
        this.userService = userService;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }
    
    @Transactional(readOnly = true)
    public NoteResponse getNote(Long id, String userName){
        Note note = noteRepository.findByIdAndOwnerName(id,userName)
            .orElseThrow(() -> new ResourceNotFoundException("Note not found"));
        return NoteResponse.from(note);
    }
    
    @Transactional(readOnly = true)
    public List<NoteResponse> getNotes(String userName, String query){
        List<Note> notes = noteRepository.searchNotes(userName, "%" + query + "%");    
        List<NoteResponse> res = new ArrayList<>();
        for(Note n:notes){
            res.add(NoteResponse.from(n));
        }
        return res;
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
        User user = userService.getUserByName(userName);
        for(ImportedNote note : notes){
            if(note == null || note.text() == null || note.text().isBlank() || note.text().length() > 255){
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid note from oldnotes service");
            }
            noteRepository.save(new Note(note.text(), user));
        }   
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> getAllNotes(){
        Iterable<Note> notes = noteRepository.findAll();
        List<NoteResponse> res = new ArrayList<>();
        for(Note n:notes){
            res.add(NoteResponse.from(n));
        }
        return res;
    }

    @Transactional
    public void deleteNotesByOwner(User user){
        noteRepository.deleteByOwner(user);
    }

    
}
