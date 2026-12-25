# Mass Assignment

**Category:** [API3:2023 Broken Object Property Level Authorization](https://owasp.org/API-Security/editions/2023/en/0xa3-broken-object-property-level-authorization/) (OWASP API Security Top 10), CWE-915.

**Impact:** Anyone can register as an administrator and read every note, or take over another user's account.

Spring can turn the JSON of a request into a Java object. Mass assignment
happens when that object has fields the client should not control, and the
server saves them without checking.

## The vulnerable code

Each user has a private field that says whether they are an administrator:

```java
private boolean admin;
```

Only administrators can read all the notes, at `GET /api/admin/notes`. Everyone
else gets a `404`.

The registration endpoint receives the whole `User` entity:

```java
@PostMapping("/register")
@ResponseStatus(HttpStatus.CREATED)
public void registerUser(@RequestBody User user) {
    BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    String passwordHash = encoder.encode(user.getPasswordHash());
    user.setPasswordHash(passwordHash);
    userRepository.save(user);
}
```

The endpoint only needs a name and a password, but `User` also has `id` and
`admin`. The client can send those two as well, and `save` stores them.

## The attack

### Becoming an administrator

The attacker adds one extra field, `"admin":true`, to a normal registration:

```bash
curl -i -X POST http://localhost:8080/api/register \
  -H "Content-Type: application/json" \
  -d '{"name":"carlos","passwordHash":"1234","admin":true}'
# HTTP/1.1 201
```

Then he logs in and asks for all the notes:

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/login \
  -H "Content-Type: application/json" \
  -d '{"name":"carlos","password":"1234"}')

curl -i http://localhost:8080/api/admin/notes -H "Authorization: Bearer $TOKEN"
```

The response is `200` with the notes of every user.

![Carlos registers with admin set to true and reads all the notes](images/mass-assignment-attack.png)

### Taking over Bob's account

The `id` field is dangerous too. Bob is user 2, so the attacker registers with
that `id` and a new password:

```bash
curl -i -X POST http://localhost:8080/api/register \
  -H "Content-Type: application/json" \
  -d '{"id":2,"name":"bob","passwordHash":"1234"}'
# HTTP/1.1 201
```

User 2 already exists, so `save` updates that row instead of creating a new one.
The attacker logs in as Bob with the new password and reads his private note:

```
HTTP/1.1 200
{"text":"FLAG{b0la_r34d_b0bs_n0t3}","owner":"bob","id":2}
```

The real Bob can no longer log in, because his password has changed.

![Registering with Bob's id replaces his password and gives access to his note](images/mass-assignment-takeover.png)

## The fix

The endpoint now receives a class that only has the fields a new user can
choose:

```java
public record RegisterRequest(String name, String password) {
}
```

The server creates the `User` itself:

```java
@PostMapping("/register")
@ResponseStatus(HttpStatus.CREATED)
public void registerUser(@RequestBody RegisterRequest registerRequest) {
    if (userRepository.findByName(registerRequest.name()).isPresent()) {
        throw new ResponseStatusException(HttpStatus.CONFLICT);
    }
    BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    String passwordHash = encoder.encode(registerRequest.password());
    User user = new User(registerRequest.name(), passwordHash);
    userRepository.save(user);
}
```

If the client sends `admin` or `id`, they are ignored, because
`RegisterRequest` has nowhere to put them. New users are never administrators,
and the database always chooses the `id`.

The `409 Conflict` is not what stops the attack. It gives a clear answer when
the name is taken, instead of a `500` from the database.

![Carlos can still register, but the admin endpoint returns 404](images/mass-assignment-fixed.png)

![Registering as Bob returns 409 and his account does not change](images/mass-assignment-takeover-fixed.png)

## The test

There is one test for each attack:

```java
@Test
void cannotRegisterAsAdmin() throws Exception {
    mockMvc.perform(post("/api/register")
            .content("""
            {"admin":true,"name":"charles","password":"1234C","passwordHash":"1234C"}
            """)
            .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isCreated());

    mockMvc.perform(get("/api/admin/notes")
            .header("Authorization", bearer("charles")))
            .andExpect(status().isNotFound());
}

@Test
void cannotOverwriteExistingUser() throws Exception {
    mockMvc.perform(post("/api/register")
            .content("""
            {"id":2,"name":"bob","password":"1234C","passwordHash":"1234C"}
            """)
            .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isConflict());

    mockMvc.perform(post("/api/login")
            .content("""
            {"name":"bob","password":"1234C"}
            """)
            .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isUnauthorized());
}
```

Both fail with the vulnerable code: Charles gets `200` from the admin endpoint,
and registering as Bob returns `201`. With the fix, both pass.

The JSON sends the password twice because the vulnerable version reads
`passwordHash` and the fixed one reads `password`. Each version ignores the
other field.

## What I learned

- **`private` does not protect a field from JSON.** `admin` is private and has
  no setter, and I thought the attack also needed a constructor that accepts it.
  It does not. Jackson, the library that reads the JSON, sees the getter
  `isAdmin()`, works out that there is a property called `admin`, and writes to
  the private field directly.
- **One flaw can give more than one attack.** I was only thinking about `admin`
  until I looked at the other fields. Adding `user.setAdmin(false)` would have
  stopped the first attack and left Bob's account open.
- **A test can fail for the wrong reason.** My first version failed on the
  vulnerable code, but only because the password field had a different name. It
  was not detecting the attack at all. Now it fails because Charles really
  becomes an administrator.
