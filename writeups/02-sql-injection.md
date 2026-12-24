# SQL Injection

**Category:** [A05:2025 Injection](https://owasp.org/Top10/2025/A05_2025-Injection/) (OWASP Top 10), CWE-89.

**Impact:** Any user can read every note in the database, including other users' private notes.

SQL injection happens when an application puts user input directly into a SQL
query. The database cannot tell which part is code and which part is data, so
the input can change what the query does.

## The vulnerable code

```java
@GetMapping("/search")
public List<Note> getNotes(@RequestParam("q") String q, @RequestHeader("X-User") String user) {
    String sql = "SELECT * FROM note WHERE owner = '" + user + "' AND text LIKE '%" + q + "%'";
    return entityManager.createNativeQuery(sql, Note.class).getResultList();
}
```

The code builds the query by joining strings. Both `q` and `user` come from the
request, so the client controls part of the SQL.

## The attack

```bash
curl -i -G -H "X-User: alice" --data-urlencode "q=' OR 1=1 --" http://localhost:8080/api/notes/search
```

The database receives this query:

```sql
SELECT * FROM note WHERE owner = 'alice' AND text LIKE '%' OR 1=1 --%'
```

- The `'` closes the search text early.
- `OR 1=1` adds a condition that is always true.
- `--` comments out the rest of the line, so the leftover `%'` does not cause an error.

`AND` is evaluated before `OR`, so the database reads it as
`(owner = 'alice' AND text LIKE '%') OR 1=1`. The owner check is still there,
but it no longer matters. Alice gets every note, including Bob's flags.

![Alice searches for milk and gets her note, then uses SQL injection and gets all the notes](images/sqli-attack.png)

## The fix

```java
@GetMapping("/search")
public List<Note> getNotes(@RequestParam("q") String q, @RequestHeader("X-User") String user) {
    String sql = "SELECT * FROM note WHERE owner = :owner AND text LIKE :q";
    return entityManager.createNativeQuery(sql, Note.class)
            .setParameter("owner", user)
            .setParameter("q", "%" + q + "%")
            .getResultList();
}
```

Now the query and the values are sent separately. The values are always treated
as data, so they cannot change the query. The same attack only searches for
notes that contain the text `' OR 1=1 --`, and there are none.

The attack used `q`, but `user` is a parameter too. It comes from the `X-User`
header, which the client can also change.

![The same attack returns an empty list and the normal search still works](images/sqli-fixed.png)

## The test

```java
@Test
void searchIsNotVulnerableToSqlInjection() throws Exception {
    mockMvc.perform(get("/api/notes/search")
                    .param("q", "' OR 1=1 -- ")
                    .header("X-User", "alice"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.owner != 'alice')]").isEmpty());
}

@Test
void aliceCanSearchHerOwnNotes() throws Exception {
    mockMvc.perform(get("/api/notes/search")
                    .param("q", "milk")
                    .header("X-User", "alice"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));
}
```

The first test sends the attack and checks that Alice does not get anyone
else's notes. The second test checks that the normal search still works.

Without the fix, the first test fails because the response contains Bob's two
notes.

## What I learned

- **Separate code from data.** Removing quotes from the input would only hide
  the problem, and it would break searches like `O'Brien`. Parameters remove
  the cause.
- **An empty list can hide a broken fix.** In my first version I forgot the `%`
  around `q`. The attack would have returned nothing, but the normal search
  would have returned nothing too. That is why I test both.
- **Test what you want to protect.** My first test expected zero notes, but it
  would fail if Alice had a note with that text. Now it checks that every note
  belongs to her.

**Known limitation:** the API still trusts the `X-User` header, so Alice could
pretend to be Bob. I will fix that with JWT later in this project.