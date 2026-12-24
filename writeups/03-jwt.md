# Broken JWT Validation

**Category:** [A01:2025 Broken Access Control](https://owasp.org/Top10/2025/A01_2025-Broken_Access_Control/) (OWASP Top 10), CWE-347 (Improper Verification of Cryptographic Signature).

**Impact:** Any logged-in user can read every other user's private notes by editing their own token.

A JSON Web Token (JWT) is how the server knows who is making a request. After
login it hands the client a signed token; the client sends it back on every
request. The token has three parts separated by dots, `header.payload.signature`.
The header and payload are only Base64-encoded, so anyone can read and rewrite
them. The signature is computed from them with a secret that only the server
knows, and it is what proves the token has not been tampered with.

## The vulnerable code

```java
public String readToken(String token) {
    return JWT.decode(token).getSubject();
}
```

`decode` splits the token and reads the payload, but it never looks at the
signature. The `algorithm` field, which holds the secret, is not used anywhere
in this method. The controller then trusts the name it returns:

```java
String user = jwtService.readToken(authorization.substring(7));
return noteRepository.findByIdAndOwner(id, user)...
```

So the server believes whatever name the payload contains. Without a signature
check, a JWT is just a username in Base64.

## The attack

Alice logs in and gets her own token. Note 4 belongs to Bob, so with her token
she gets `404`:

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/login \
  -H "Content-Type: application/json" \
  -d '{"name":"alice","password":"letmein"}')

curl -i http://localhost:8080/api/notes/4 -H "Authorization: Bearer $TOKEN"
# HTTP/1.1 404
```

Now she forges a token. She keeps the header and the signature from her real
token, and only rewrites the payload from `{"sub":"alice"}` to `{"sub":"bob"}`:

```bash
HEADER=$(echo $TOKEN | cut -d. -f1)
SIGNATURE=$(echo $TOKEN | cut -d. -f3)
PAYLOAD=$(echo -n '{"sub":"bob"}' | base64 | tr -d '=')
FORGED="$HEADER.$PAYLOAD.$SIGNATURE"

curl -i http://localhost:8080/api/notes/4 -H "Authorization: Bearer $FORGED"
```

```
HTTP/1.1 200
{"text":"FLAG{jwt_d3c0d3_1s_n0t_v3r1fy}","owner":"bob","id":4}
```

The signature is still Alice's and does not match the new payload, but the
server never checks it, so the forged token works.

![With Alice's real token note 4 returns 404; with the forged token it returns Bob's flag](images/jwt-attack.png)

## The fix

```java
public String readToken(String token) {
    try {
        return JWT.require(algorithm).build().verify(token).getSubject();
    } catch (JWTVerificationException e) {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
}
```

`verify` recomputes the signature from the token's header and payload using the
server's secret and compares it with the signature that arrived. For the forged
token the two do not match, so `verify` throws instead of returning a name. The
`catch` turns that into a `401 Unauthorized`, the right answer for a token the
server does not trust.

The secret itself is never written in the code. It comes from the `JWT_SECRET`
environment variable, and falls back to a random value at startup so the project
still runs with no setup:

```properties
jwt.secret=${JWT_SECRET:${random.uuid}}
```

![Alice's real token still works and the forged token now returns 401](images/jwt-fixed.png)

## The test

```java
private String bearer(String name) {
    return "Bearer " + jwtService.createToken(name);
}

// a forged token: alice's token with the subject rewritten to bob, same signature
private String forgedBob() {
    String[] parts = jwtService.createToken("alice").split("\\.");
    String payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("{\"sub\":\"bob\"}".getBytes());
    return "Bearer " + parts[0] + "." + payload + "." + parts[2];
}

@Test
void forgedTokenIsRejected() throws Exception {
    mockMvc.perform(get("/api/notes/4").header("Authorization", forgedBob()))
            .andExpect(status().isUnauthorized());
}
```

`forgedBob` builds the same attack in Java: a real token with its payload
rewritten to Bob and Alice's signature left untouched. The test expects `401`.

With the vulnerable `decode` the server returns `200` with Bob's note, so the
test fails. With `verify` it returns `401` and the test passes.

## What I learned

- **Decoding is not verifying.** Many JWT libraries offer a method that reads
  the token and another that checks the signature, and they are easy to confuse.
  Reading tells you what the token claims; only verifying tells you it is true.
- **A signature only protects what it covers.** The secret never leaves the
  server, so an attacker cannot compute a valid signature for a changed payload.
  But a stolen, unmodified token is still valid, which is why real tokens travel
  over HTTPS and carry an expiry.
- **The fix replaced the `X-User` header from the earlier flaws.** The header let
  the client name itself with no proof. A verified JWT ties the name to a login
  and a signature, so the client can no longer just claim to be someone else.
