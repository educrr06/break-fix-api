# Broken Function Level Authorization

**Category:** [API5:2023 Broken Function Level Authorization](https://owasp.org/API-Security/editions/2023/en/0xa5-broken-function-level-authorization/) (OWASP API Security Top 10), CWE-862 (Missing Authorization).

**Impact:** Any logged-in user can delete other users, then take a deleted user's name and read their private notes.

An API can have functions that only some users should call, such as the ones
for administrators. This flaw happens when the server checks who is calling, but
not whether that user is allowed to use the function.

## The vulnerable code

`GET /api/admin/notes` was already protected. The new endpoint to delete users
was not:

```java
@DeleteMapping("/users/{id}")
@ResponseStatus(HttpStatus.NO_CONTENT)
public void deleteUser(@PathVariable Long id, @RequestHeader("Authorization") String authorization) {
    jwtService.readToken(authorization.substring(7));
    User userDelete = userRepository.findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    userRepository.delete(userDelete);
}
```

`readToken` rejects a missing or forged token, so the server knows who is
calling. It never checks that the caller has permission to do this. The path
starts with `/api/admin`, but that is only a name and does not protect anything.

## The attack

### Deleting Bob

Alice is a normal user. She logs in and tries both admin endpoints with the same
token:

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/login \
  -H "Content-Type: application/json" \
  -d '{"name":"alice","password":"letmein"}')

curl -i http://localhost:8080/api/admin/notes -H "Authorization: Bearer $TOKEN"
# HTTP/1.1 404

curl -i -X DELETE http://localhost:8080/api/admin/users/2 -H "Authorization: Bearer $TOKEN"
# HTTP/1.1 204
```

The first one rejects her. The second one deletes Bob, who is user 2.

![Alice gets 404 from the admin notes but 204 when she deletes Bob](images/function-level-attack.png)

### Becoming Bob

Deleting Bob did not delete his notes, and each note only stores the name of its
owner. With Bob gone, his name is free, so Alice registers with it:

```bash
curl -i -X POST http://localhost:8080/api/register \
  -H "Content-Type: application/json" \
  -d '{"name":"bob","password":"hacked"}'
# HTTP/1.1 201

BOB=$(curl -s -X POST http://localhost:8080/api/login \
  -H "Content-Type: application/json" \
  -d '{"name":"bob","password":"hacked"}')

curl -i http://localhost:8080/api/notes/2 -H "Authorization: Bearer $BOB"
```

The response is the private note of the original Bob:

```
HTTP/1.1 200
{"text":"FLAG{b0la_r34d_b0bs_n0t3}","owner":"bob","id":2}
```

The [BOLA fix](01-bola.md) is still working here. It checks that the name in the
token is the owner of the note, and now that name belongs to Alice's new
account.

![After Bob is deleted, registering with his name gives access to his note](images/function-level-takeover.png)

In a real application, a normal user could destroy critical data and read
sensitive data that belonged to someone else.

## The fix

There are two problems, so there are two changes.

**1. Check the role.** The check is now in `AdminService`, and `deleteUser`
starts with it:

```java
private void requireAdmin(String authorization) {
    String userName = jwtService.readToken(authorization.substring(7));
    User user = userRepository.findByName(userName)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    if (!user.isAdmin()) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
```

**2. Delete the notes with the user.** With only the first change, the second
attack would still work every time a real administrator deleted someone:

```java
@Transactional
public void deleteUser(Long id, String authorization) {
    requireAdmin(authorization);
    User userDelete = userRepository.findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    userRepository.delete(userDelete);
    noteRepository.deleteByOwner(userDelete.getName());
}
```

`@Transactional` makes both deletions succeed or fail together. Without it, the
user is deleted, the second step fails and the notes stay in the database.

Alice now gets a `404`. Trying to register as Bob returns `409`, which proves
that he still exists:

![Alice can no longer delete Bob, and his name is still taken](images/function-level-fixed.png)

## The test

There is one test for each change:

```java
@Test
void normalUserCannotDeleteUsers() throws Exception {
    mockMvc.perform(post("/api/register")
            .content("""
            {"name":"victim1","password":"pass"}
            """)
            .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isCreated());
    mockMvc.perform(delete("/api/admin/users/" + userRepository.findByName("victim1").get().getId())
            .header("Authorization", bearer("alice")))
            .andExpect(status().isNotFound());
    assertTrue(userRepository.findByName("victim1").isPresent());
}

@Test
void deletingAUserAlsoDeletesTheirNotes() throws Exception {
    userRepository.save(new User("admin", "pass", true));
    mockMvc.perform(post("/api/register")
            .content("""
            {"name":"victim2","password":"pass"}
            """)
            .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isCreated());
    Note note = noteRepository.save(new Note("note1", "victim2"));
    mockMvc.perform(delete("/api/admin/users/" + userRepository.findByName("victim2").get().getId())
            .header("Authorization", bearer("admin")))
            .andExpect(status().isNoContent());
    assertTrue(userRepository.findByName("victim2").isEmpty());
    assertTrue(noteRepository.findById(note.getId()).isEmpty());
}
```

Without the role check, the first test fails because Alice gets `204`. Without
the line that deletes the notes, the second one fails because the note is still
there. With both changes, both pass.

The status code is not enough. It can be wrong, and it says nothing about the
notes, so both tests also look at the database.

## What I learned

- **A small design decision can become a serious flaw.** Linking each note to
  its owner by name looked harmless when I started this API. It is a silly
  detail, but critical and hard to see, and I only found it because I deleted a
  user. In a larger project I would use a foreign key to the user's `id`, which
  is not reused.
- **Fixing the flaw I was looking for was not enough.** The role check stops
  Alice, but the notes would still be exposed after a legitimate deletion.
- **The check belongs next to the action.** I first copied it into both
  endpoints, then moved it to a service so I would not repeat myself. Now it is
  inside `deleteUser`, so nobody can call that method and forget the check. A new
  admin method still has to remember it, and protecting all of `/api/admin/**`
  with Spring Security would cover that too.
