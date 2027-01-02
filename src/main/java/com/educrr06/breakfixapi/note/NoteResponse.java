package com.educrr06.breakfixapi.note;

public record NoteResponse(Long id, String text, String owner) {
    public static NoteResponse from(Note n) {
        return new NoteResponse(n.getId(), n.getText(), n.getOwner().getName());
    }
}
