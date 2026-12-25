# Missing Rate Limiting on Login (Brute Force)

**Category:** [API4:2023 Unrestricted Resource Consumption](https://owasp.org/API-Security/editions/2023/en/0xa4-unrestricted-resource-consumption/) (OWASP API Security Top 10), CWE-307 (Improper Restriction of Excessive Authentication Attempts).

**Impact:** Anyone can try passwords without limit and brute-force a user's account.

The login checks a password and answers `200` with a token or `401`. Nothing
counts how many times a client tries, so an attacker can keep guessing until a
password works.

## The vulnerable code

```java
@PostMapping("/login")
public String loginUser(@RequestBody LoginRequest request) {
    BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    User user = userRepository.findByName(request.name())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

    if (encoder.matches(request.password(), user.getPasswordHash())) {
        return jwtService.createToken(request.name());
    }
    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
}
```

The password hashing with BCrypt is correct, but there is no cost for failing.
The same client can call `/api/login` thousands of times a second.

## The attack

`alice`'s password is a weak one (`letmein`). With a wordlist and
[Hydra](https://github.com/vanhauser-thc/thc-hydra), the attacker tries each
candidate against the login until one returns a token:

```bash
printf '123456\npassword\nqwerty\nletmein\nadmin\n' > passwords.txt

hydra -l alice -P passwords.txt -s 8080 localhost \
  http-post-form "/api/login:{\"name\"\:\"alice\",\"password\"\:\"^PASS^\"}:H=Content-Type\: application/json:F=Unauthorized" -f
```

The JSON body carries `^PASS^`, which Hydra replaces with each password. The
colons inside the body and the `Content-Type` header are escaped with `\:`, and
the fail condition (`F=Unauthorized`) goes last, after the header.

Hydra finds the password in seconds:

```
[8080][http-post-form] host: localhost   login: alice   password: letmein
1 of 1 target successfully completed, 1 valid password found
```

![Hydra brute-forces the login and recovers alice's password](images/rate-limit-attack.png)

## The fix

The idea is to count failed attempts per `user + IP` and, after five, refuse
new tries for a while with `429 Too Many Requests`.

A small object holds the counter and the time of the last failure:

```java
public class LoginAttempt {
    private int attempts;
    private LocalDateTime lastAttempt;

    public LoginAttempt(int attempts, LocalDateTime lastAttempt) {
        this.attempts = attempts;
        this.lastAttempt = lastAttempt;
    }

    public void updateAttempts() {
        this.attempts++;
        this.lastAttempt = LocalDateTime.now();
    }
    // getters
}
```

A service keeps the counters in memory and decides when a key is blocked:

```java
@Service
public class LoginAttemptService {
    private final Map<String, LoginAttempt> loginAttempts = new ConcurrentHashMap<>();

    public boolean isBlocked(String name, String ipAddress) {
        String key = name + ":" + ipAddress;
        LoginAttempt attempt = loginAttempts.get(key);
        return attempt != null
            && attempt.getAttempts() >= 5
            && attempt.getLastAttempt().plusMinutes(15).isAfter(LocalDateTime.now());
    }

    public void recordLoginAttempt(String name, String ipAddress) {
        String key = name + ":" + ipAddress;
        LoginAttempt attempt = loginAttempts.get(key);
        if (attempt == null || attempt.getLastAttempt().plusMinutes(15).isBefore(LocalDateTime.now())) {
            loginAttempts.put(key, new LoginAttempt(1, LocalDateTime.now()));
        } else {
            attempt.updateAttempts();
        }
    }

    public void resetAttempts(String name, String ipAddress) {
        loginAttempts.remove(name + ":" + ipAddress);
    }
}
```

The login checks the block **before** verifying the password, so a blocked
client never reaches the expensive BCrypt check and cannot get in even with the
right password:

```java
@PostMapping("/login")
public String loginUser(@RequestBody LoginRequest loginRequest, HttpServletRequest request) {
    BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    User user = userRepository.findByName(loginRequest.name())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

    if (loginAttemptService.isBlocked(user.getName(), request.getRemoteAddr())) {
        throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
    }
    if (encoder.matches(loginRequest.password(), user.getPasswordHash())) {
        loginAttemptService.resetAttempts(user.getName(), request.getRemoteAddr());
        return jwtService.createToken(loginRequest.name());
    }
    loginAttemptService.recordLoginAttempt(user.getName(), request.getRemoteAddr());
    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
}
```

A correct login clears the counter, and the block expires 15 minutes after the
last failure, so a real user who mistypes their password is not locked out for
long.

Hydra is a poor tool to *prove* the fix, because it reads a `401` as HTTP Basic
auth and a `429` (which has no "Unauthorized" in its body) as a success. A plain
loop with `curl` shows it clearly: five tries are allowed, and the sixth is cut
off.

```bash
for i in $(seq 1 7); do
  code=$(curl -s -o /dev/null -w "%{http_code}" -X POST localhost:8080/api/login \
    -H 'Content-Type: application/json' --data '{"name":"alice","password":"wrong"}')
  echo "Attempt $i -> HTTP $code"
done
```

```
Attempt 1 -> HTTP 401
Attempt 2 -> HTTP 401
Attempt 3 -> HTTP 401
Attempt 4 -> HTTP 401
Attempt 5 -> HTTP 401
Attempt 6 -> HTTP 429
Attempt 7 -> HTTP 429
```

![After five failures the login answers 429 Too Many Requests](images/rate-limit-fixed.png)

## The test

The test sends five wrong passwords, which are allowed, and checks that the
sixth is refused with `429`:

```java
@Test
void loginIsRateLimitedAfterTooManyFailures() throws Exception {
    for (int i = 0; i < 5; i++) {
        mockMvc.perform(post("/api/login")
                .content("""
                {"name":"alice","password":"wrong"}
                """)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    mockMvc.perform(post("/api/login")
            .content("""
            {"name":"alice","password":"wrong"}
            """)
            .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isTooManyRequests());
}
```

With the vulnerable code the sixth attempt is still `401`, so the test fails.
With the fix it is `429`, and the test passes.

## What I learned

- **A counter that reads and then writes in two steps has a race condition.** My
  `recordLoginAttempt` checks the count and then increments it, and those two
  steps are not atomic. When many requests arrive at exactly the same time, they
  all read a low count before any of them writes, so a burst can slip a few extra
  tries past the limit. Hydra showed this: run in parallel, it got several
  guesses in before the block kicked in. The lockout still works — it turns
  millions of possible guesses into a handful — but the exact threshold is not
  as sharp as it looks. The clean fix is an atomic update (`compute`/`merge` on
  the `ConcurrentHashMap`).
- **Counting by user and counting by IP each have a downside.** Locking a user
  after failures lets an attacker lock a victim out on purpose (a denial of
  service). Locking an IP punishes everyone behind the same NAT and is dodged by
  rotating IPs. The real answer is to combine both, which is why the key here is
  `user + IP`.
- **`getRemoteAddr()` is not always the real client.** Behind a proxy or load
  balancer it returns the proxy's IP, and the real one is in the
  `X-Forwarded-For` header. On localhost it is fine.
