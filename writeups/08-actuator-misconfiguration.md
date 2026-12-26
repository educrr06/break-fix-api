# Security Misconfiguration (Spring Boot Actuator)

**Category:** [API8:2023 Security Misconfiguration](https://owasp.org/API-Security/editions/2023/en/0xa8-security-misconfiguration/) (OWASP API Security Top 10), CWE-16 (Configuration).

**Impact:** Anyone, with no token, can read the application's configuration through an open Actuator endpoint. If the JWT signing secret is in that configuration, an attacker can forge a token for any user and read their private notes.

Spring Boot Actuator adds endpoints that let an operations team watch the
application from the outside: whether it is alive, how much memory it uses, which
configuration it started with. They are meant for the people who run the service,
not for the public. This flaw is not a bug in the code. It is one line of
configuration that exposes all of them.

## The vulnerable code

There is no vulnerable Java here. The flaw lives in two lines added to
`application.properties`:

```properties
management.endpoints.web.exposure.include=*
management.endpoint.env.show-values=always
```

The first line publishes **every** Actuator endpoint on the web, not just
`health`. The second removes the mask that Spring puts over values that look like
secrets. Both are tempting to copy from a tutorial "just to debug", and both are
easy to leave in production.

With that in place, `GET /actuator` lists everything: `env`, `beans`,
`configprops`, `threaddump`, `mappings`, and more. None of them asks for a token.

## The attack

The API signs its JWTs with the secret in `jwt.secret`. In production that secret
is a fixed value set through an environment variable, so the app is started the
same way an attacker would find it:

```bash
JWT_SECRET=secret-token-test-pentest ./mvnw spring-boot:run
```

### Stealing the secret

The `env` endpoint prints the configuration the app started with, the signing
secret included, to anyone who asks:

```bash
curl -s http://localhost:8080/actuator/env/jwt.secret
```

```json
{"property":{"source":"systemEnvironment","value":"secret-token-test-pentest"}, ...}
```

No login, no token. The secret is now in the attacker's hands.

![/actuator/env prints the JWT secret in clear text, with no authentication](images/actuator-env-leak.png)

### Forging a token

The secret is the key used to sign and verify every token. Whoever holds it can
sign a token for any user. On [jwt.io](https://jwt.io), with the payload set to
Bob (`{"sub":"bob"}`, exactly what `JwtService.createToken` produces) and the
stolen secret in the signature field, the site builds a token that the server
will accept as genuine:

![jwt.io builds a valid token for Bob, signed with the stolen secret](images/actuator-forge.png)

### Reading Bob's note

That forged token is used against the note endpoint from flaw 1:

```bash
TOKEN="eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJib2IifQ.MNqZ3lRWH6_m6bmbN8vWAxBEdCeT4-ZelsGayYktjGs"

curl -s http://localhost:8080/api/notes/2 -H "Authorization: Bearer $TOKEN"
```

```
{"text":"FLAG{b0la_r34d_b0bs_n0t3}","owner":"bob","id":2}
```

![A token forged with the stolen secret returns Bob's private note](images/actuator-attack.png)

On its own, Actuator "only" leaks configuration. Chained with the signing secret,
it hands over every account: **leaked secret → forged token → another user's
data**. This is the same mistake that exposed data from around 800,000
Volkswagen electric cars in late 2024, through a
[misconfigured Spring Boot Actuator](https://www.theregister.com/2025/01/06/volkswagen_ev_data_exposed/).

## The fix

The fix is in the configuration, not in the Java. Expose only what a monitor
needs, and remove the line that unmasks values:

```properties
management.endpoints.web.exposure.include=health
```

`health` still answers, so a load balancer or Kubernetes can still check that the
app is alive. Every other endpoint is no longer published, and Spring returns
`404` for it. The Actuator dependency stays; the tool is useful, the mistake was
opening all of it.

```bash
curl -i -s http://localhost:8080/actuator/env | head -1
# HTTP/1.1 404

curl -i -s http://localhost:8080/actuator/health | head -1
# HTTP/1.1 200
```

![After the fix, /actuator/env returns 404](images/actuator-fixed.png)

## The test

The test checks both sides: the dangerous endpoints are gone, and `health` still
works.

```java
@Test
void actuatorVulnerableEndpointsAreNotExposed() throws Exception {
    mockMvc.perform(get("/actuator/env"))
            .andExpect(status().isNotFound());
    mockMvc.perform(get("/actuator/beans"))
            .andExpect(status().isNotFound());
}

@Test
void actuatorHealthEndpointIsExposed() throws Exception {
    mockMvc.perform(get("/actuator/health"))
            .andExpect(status().isOk());
}
```

With `include=*`, the first test fails because `env` answers `200`. With
`include=health`, both pass. Checking `env` alone was not enough: `beans`,
`configprops` and the others leak too, so the test asserts that the closed state
holds, not just that one door is shut.

## What I learned

- **The code can be correct and the app still vulnerable.** Every previous flaw
  was a line of Java. This one was a line of configuration, and it quietly
  undid the JWT fix I was proud of: with the secret public, verifying the
  signature protects nothing.
- **A generated secret is not the same each time it is read.** `jwt.secret` was
  `${JWT_SECRET:${random.uuid}}`. When I ran the app with no environment
  variable, `/actuator/env` showed a different UUID on every refresh, and the
  attack failed. The reason is that `random.uuid` is resolved again on each read:
  the value Actuator shows is not the one the app baked in at startup to sign
  tokens. The attack only works with a fixed secret, which is exactly how
  production is deployed.
- **Default to closed, and keep internal endpoints internal.** Spring exposes
  only `health` by default for a reason. Even `health` is open to everyone here;
  in a real deployment I would keep the management endpoints off the public
  network or behind authentication, so that only operators and internal services
  can reach them.
