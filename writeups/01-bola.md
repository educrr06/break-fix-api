# Broken Object Level Authorization (BOLA)

**Category:** API1:2023 Broken Object Level Authorization.

**Impact:** Any user can read another user's private notes by changing the ID in the URL.

BOLA happens when an API does not check if a user is allowed to see
another user's data. In other words, the API does not check authorization.

## The vulnerable code

```java
@GetMapping("/{id}")
public Note getNote(@PathVariable long id) {
    return noteRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
}
```

The code looks up the note only by the ID in the request. It never checks if the user is the owner of the note.

## The attack

```bash
curl -i -H "X-User: alice" http://localhost:8080/api/notes/2
```
The attacker, Alice, sends a request to the API with the ID of a note that belongs to Bob.

The API returns 200 OK and Bob's private note, including the flag, even though Alice is not authorized to read it.

![alt text](images/bola-attack.png)

## The fix

```java
@GetMapping("/{id}")
public Note getNote(@PathVariable Long id, @RequestHeader("X-User") String user) {
    return noteRepository.findByIdAndOwner(id, user)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
}
```

Now the code looks up the note by the ID and the owner.

If the note belongs to another user, the API returns 404 Not Found, so the attacker cannot read it or even know that it exists.

![alt text](images/bola-fixed.png)

## The test

```java
@Test
void aliceCannotReadBobsNote() throws Exception {
    mockMvc.perform(get("/api/notes/2").header("X-User", "alice"))
            .andExpect(status().isNotFound());
}

@Test
void bobCanReadHisOwnNote() throws Exception {
    mockMvc.perform(get("/api/notes/2").header("X-User", "bob"))
            .andExpect(status().isOk());
}
```

The first test checks that Alice cannot read Bob's note. The second test
checks that Bob can still read his own note, so the fix does not block the
real owner.

Without the fix, the first test fails because the API returns `200` instead
of `404`.

## What I learned

- **Knowing who you are is not the same as knowing what you can do.**
  Authentication and authorization are two different checks. Even with a
  perfect login, this API would still leak Bob's note.
- **A 404 can hide a broken fix.** I first used `@Param` instead of
  `@RequestHeader`. The code compiled, but the user would always be `null`:
  Alice would get her `404`, and Bob would be locked out of his own note.
  That is why I test both the attacker and the real owner.
- **Status codes leak information.** A `403` tells the attacker that the note
  exists. A `404` does not.

**Known limitation:** the API trusts the `X-User` header, so Alice could still
pretend to be Bob. That is an authentication problem, and I will fix it with
JWT later in this project.