# Unsafe Consumption of APIs (Trusting an External Service)

**Category:** [API10:2023 Unsafe Consumption of APIs](https://owasp.org/API-Security/editions/2023/en/0xaa-unsafe-consumption-of-apis/) (OWASP API Security Top 10), CWE-20 (Improper Input Validation).

**Impact:** Whoever controls an external service can overwrite or take away any user's notes, without ever sending a request to this API.

This API lets users import their notes from another service, which I called
**OldNotes**. For my code, OldNotes is a black box: I cannot see how it works or
whether someone has broken into it. The mistake is assuming that it is safe.

The user does nothing wrong here. `alice` only presses "import", and `bob` loses
a note.

## The vulnerable code

```java
@PostMapping("/import")
@ResponseStatus(HttpStatus.CREATED)
public void importNotes(@RequestHeader("Authorization") String authorization) {
    jwtService.readToken(authorization.substring(7));
    Note[] notes = RestClient.create().get().uri(oldNotesUrl).retrieve().body(Note[].class);
    noteRepository.saveAll(List.of(notes));
}
```

The token is checked, so the *user* is not trusted blindly. The *response* is.
It is turned directly into `Note` entities, so OldNotes decides all three fields:

- **`id`**: if that note already exists, `saveAll` updates it instead of creating
  a new one.
- **`owner`**: the note belongs to whoever OldNotes says.
- **`text`**: anything, including nothing.

The name in the token is read and thrown away.

## The attack

OldNotes is a JSON file served by Python on port 9000, so "hacking" it means
editing that file. A normal response has only `text` and `owner`. The attacker
adds the `id` of one of bob's notes:

```bash
mkdir -p ~/oldnotes && cd ~/oldnotes
cat > notes.json <<'JSON'
[
  { "id": 2, "text": "THIS NOTE WAS OVERWRITTEN BY OLDNOTES", "owner": "alice" },
  { "text": "Rent a car", "owner": "alice" }
]
JSON
python3 -m http.server 9000 --bind 127.0.0.1
```

Then, in another terminal, alice imports her notes as usual:

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/login -H 'Content-Type: application/json' \
  --data '{"name":"alice","password":"letmein"}')

curl -s localhost:8080/api/internal/notes     # before
curl -i -X POST localhost:8080/api/notes/import -H "Authorization: Bearer $TOKEN"
curl -s localhost:8080/api/internal/notes     # after
```

![Note 2 belongs to bob before the import and to alice after it](images/unsafe-api-attack.png)

Note 2 was bob's. Now it is alice's and the original text is gone. The second
note in the file is a normal one, so the import still looks like it worked.

### How it differs from mass assignment and SSRF

It looks like two flaws I had already fixed, but the bad data comes from a
different place:

| | Who sends the bad data | What they control |
|---|---|---|
| [SSRF](04-ssrf.md) (flaw 4) | The user | **Where** my API connects |
| [Mass assignment](05-mass-assignment.md) (flaw 5) | The user | Extra fields in the **request** |
| Unsafe consumption (this one) | A service I trust | The **response** to my API |

The technique is a mass assignment, but done through someone else's service. In
this case the URL is fixed in the configuration, so the user cannot choose it.

## The fix

**1. Only take what OldNotes is allowed to decide.** That is the text and nothing
else:

```java
public record ImportedNote(String text) {
}
```

The `id` comes from the database and the owner from alice's token:

```java
noteRepository.save(new Note(note.text(), userName));
```

The same hacked response is now harmless. Bob keeps his note, and the text from
OldNotes becomes a new note of alice's:

![Note 2 is still bob's after the import](images/unsafe-api-fixed.png)

**2. Validate every note, and import all of them or none:**

```java
@Transactional
...
if (note == null || note.text() == null || note.text().isBlank() || note.text().length() > 255) {
    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid note from oldnotes service");
}
```

If nine notes were saved and one was rejected, alice would have to import again
and the nine would be duplicated. With `@Transactional`, the exception undoes the
notes that were already saved.

**3. Expect the service to fail.** The answer is a `502 Bad Gateway` and not a
`400`, because alice's request was fine and the other server was not:

| OldNotes | Before | After |
|---|---|---|
| Is down | `500` | `502` |
| Sends something that is not JSON | `500` | `502` |
| Sends `null` or `[null]` | `500` | `502` |
| Sends an empty list | `201` | `201`, alice may have no notes there |
| Never answers | waits with no limit | `502` after 5 seconds |

**4. Do not wait forever:**

```java
JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
factory.setReadTimeout(Duration.ofSeconds(5));
this.restClient = RestClient.builder().requestFactory(factory).build();
```

This matters more than it seems. With OldNotes taking 4 seconds to answer and 12
imports running at once, a normal **search** of notes took 3 seconds. Each import
keeps a database connection while it waits, and there are only 10. One slow
provider was enough to slow down a feature that does not even use it.

The type of factory matters too. I compared it with
`SimpleClientHttpRequestFactory`, which follows redirects, so a hacked OldNotes
could send my API to another address. That would be an SSRF through the back
door. The JDK one does not follow them by default.

## What is still possible

- **Lies that look valid.** OldNotes can still send alice false notes. My API can
  check the shape of the data, but not whether it is true.
- **Too much data.** There is no limit on the size of the response or on the
  number of notes.
- **Slow imports.** The connection is still held during the call, now for 5
  seconds at most. It would be better to call OldNotes first and open the
  transaction only to save.
- **Scripts in the text.** A note can contain a `<script>` tag. This API returns
  JSON, so nothing runs here, but a website that shows the notes must escape
  them. I do not block it on import, because a note about HTML is a valid note.
- **Plain HTTP.** OldNotes runs on my own machine. A real provider must use
  HTTPS, or someone on the network could change the response without hacking
  anything.

## The test

The test starts its own fake OldNotes on a free port, sends the hacked response
and compares bob's notes before and after:

```java
@Test
void importCannotOverwriteOtherUsersNotes() throws Exception {
    oldNotesResponse = """
            [
                { "id": 2, "text": "THIS NOTE WAS OVERWRITTEN BY OLDNOTES", "owner": "alice" },
                { "text": "Rent a car", "owner": "alice" }
            ]
            """;
    String before = notesOf("bob");

    mockMvc.perform(post("/api/notes/import").header("Authorization", bearer("alice")))
            .andExpect(status().isCreated());

    assertEquals(before, notesOf("bob"));
}
```

Two more tests check that one invalid note rejects the whole import and that a
broken response returns `502`. All three fail on the vulnerable branch and pass
on `main`.

## What I learned

- **Software you did not write needs as much care as user input.** I was already
  checking what users send. I was not checking what other servers answer.
- **The victim and the user can both be innocent.** Alice did a normal import and
  bob did nothing at all. The attacker never touched this API.
- **A test you have never seen fail proves nothing.** My first version compared
  the length of bob's notes, and it passed. It also passed on the vulnerable
  branch, because that length was always `0`. I only found out by running it
  there.
- **Compare strings with `equals`, not `!=`.** My second version was red even
  with the fix, because `!=` asks if two strings are the same object.
