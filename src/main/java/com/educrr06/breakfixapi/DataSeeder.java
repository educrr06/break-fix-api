package com.educrr06.breakfixapi;

import java.util.UUID;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner{
    private final NoteRepository noteRepository;
    private final UserRepository userRepository;

    public DataSeeder(NoteRepository noteRepository, UserRepository userRepository) {
        this.noteRepository = noteRepository;
        this.userRepository = userRepository;
    }

    @Override
    public void run(String... args) throws Exception {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String bobsHash = encoder.encode(UUID.randomUUID().toString());
        String alicesHash = encoder.encode("letmein");
        //Users
        User alice = new User("alice",alicesHash,false);
        User bob = new User("bob",bobsHash,false);
        userRepository.save(alice);
        userRepository.save(bob);
        // Notes
        noteRepository.save(new Note("Buy milk",alice));
        noteRepository.save(new Note("FLAG{b0la_r34d_b0bs_n0t3}",bob));
        noteRepository.save(new Note("FLAG{sql1_0r_1_3qu4ls_1}",bob));
        noteRepository.save(new Note("FLAG{jwt_d3c0d3_1s_n0t_v3r1fy}",bob));
        noteRepository.save(new Note("FLAG{ssrf_th3_s3rv3r_4sks_f0r_m3}",bob));
        

    }
}
