package com.educrr06.breakfixapi;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner{
    private final NoteRepository noteRepository;

    public DataSeeder(NoteRepository noteRepository) {
        this.noteRepository = noteRepository;
    }

    @Override
    public void run(String... args) throws Exception {
        noteRepository.save(new Note("Buy milk","alice"));
        noteRepository.save(new Note("FLAG{b0la_r34d_b0bs_n0t3}","bob"));
        noteRepository.save(new Note("FLAG{sql1_0r_1_3qu4ls_1}","bob"));
    }
}
