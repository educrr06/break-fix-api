# break-fix-api

A small API that is vulnerable on purpose. For each flaw, I show the attack, fix the code and add a test that fails before the fix and passes after it.

> [!WARNING]
> This code is insecure by design. Run it only on your own machine and never expose it to the internet.

**Status:** 11 of 11 finished. Together they cover the whole [OWASP API Security Top 10 (2023)](https://owasp.org/API-Security/editions/2023/en/0x11-t10/), plus SQL injection.

**Click a ✅ to see the code or the write-up.**

| # | Vulnerability | Attack | Fix | Test | Write-up |
|---|---|:---:|:---:|:---:|:---:|
| 1 | Broken object level authorization (reading another user's data) | [✅](https://github.com/educrr06/break-fix-api/commit/9431d09) | [✅](https://github.com/educrr06/break-fix-api/commit/700b72d) | [✅](src/test/java/com/educrr06/breakfixapi/NoteControllerTest.java) | [✅](writeups/01-bola.md) |
| 2 | SQL injection | [✅](https://github.com/educrr06/break-fix-api/commit/6b945a7) | [✅](https://github.com/educrr06/break-fix-api/commit/ffb7ae5) | [✅](src/test/java/com/educrr06/breakfixapi/NoteControllerTest.java) | [✅](writeups/02-sql-injection.md) |
| 3 | Broken JWT validation | [✅](https://github.com/educrr06/break-fix-api/commit/6f6d1c0) | [✅](https://github.com/educrr06/break-fix-api/commit/37ad944) | [✅](src/test/java/com/educrr06/breakfixapi/NoteControllerTest.java) | [✅](writeups/03-jwt.md) |
| 4 | Server-side request forgery (SSRF) | [✅](https://github.com/educrr06/break-fix-api/commit/111d14c) | [✅](https://github.com/educrr06/break-fix-api/commit/68a63ae) | [✅](src/test/java/com/educrr06/breakfixapi/NoteControllerTest.java) | [✅](writeups/04-ssrf.md) |
| 5 | Mass assignment | [✅](https://github.com/educrr06/break-fix-api/commit/62ec930) | [✅](https://github.com/educrr06/break-fix-api/commit/1ea1633) | [✅](src/test/java/com/educrr06/breakfixapi/AuthControllerTest.java) | [✅](writeups/05-mass-assignment.md) |
| 6 | Missing rate limiting on login (brute force) | [✅](https://github.com/educrr06/break-fix-api/tree/vuln/06-rate-limiting) | [✅](https://github.com/educrr06/break-fix-api/commit/2c74987) | [✅](src/test/java/com/educrr06/breakfixapi/AuthControllerTest.java) | [✅](writeups/06-rate-limiting.md) |
| 7 | Broken function level authorization (normal user calls admin functions) | [✅](https://github.com/educrr06/break-fix-api/commit/11c0a59) | [✅](https://github.com/educrr06/break-fix-api/commit/ad34319) | [✅](src/test/java/com/educrr06/breakfixapi/AdminControllerTest.java) | [✅](writeups/07-function-level-authorization.md) |
| 8 | Security misconfiguration (exposed Spring Boot Actuator) | [✅](https://github.com/educrr06/break-fix-api/commit/8372817) | [✅](https://github.com/educrr06/break-fix-api/commit/9fa6a3c) | [✅](src/test/java/com/educrr06/breakfixapi/ActuatorSecurityTest.java) | [✅](writeups/08-actuator-misconfiguration.md) |
| 9 | Improper inventory management (forgotten old API version) | [✅](https://github.com/educrr06/break-fix-api/commit/8b23695) | [✅](https://github.com/educrr06/break-fix-api/commit/8c47326) | [✅](src/test/java/com/educrr06/breakfixapi/InventoryTest.java) | [✅](writeups/09-improper-inventory-management.md) |
| 10 | Unrestricted access to a sensitive business flow (referral abuse with fake accounts) | [✅](https://github.com/educrr06/break-fix-api/commit/373b91e) | [✅](https://github.com/educrr06/break-fix-api/commit/9f02205) | [✅](src/test/java/com/educrr06/breakfixapi/AuthControllerTest.java) | [✅](writeups/10-business-flow-abuse.md) |
| 11 | Unsafe consumption of APIs (trusting an external service) | [✅](https://github.com/educrr06/break-fix-api/commit/22e45ac) | [✅](https://github.com/educrr06/break-fix-api/commit/f88a151) | [✅](src/test/java/com/educrr06/breakfixapi/ImportNotesTest.java) | [✅](writeups/11-unsafe-api-consumption.md) |

## Run it

You need JDK 21. Maven is included through the wrapper.

```bash
git clone https://github.com/educrr06/break-fix-api.git
cd break-fix-api
./mvnw spring-boot:run
```

The API listens on `http://localhost:8080`. Data is kept in memory and resets on every restart.

Run the tests with:

```bash
./mvnw test
```

## Try the attacks

`main` has all the fixes. To try an attack, switch to the vulnerable version:

```bash
git switch vuln/02-sql-injection
./mvnw spring-boot:run
```

| Branch | Vulnerability |
|---|---|
| `vuln/01-bola` | Broken object level authorization |
| `vuln/02-sql-injection` | SQL injection |
| `vuln/03-jwt` | Broken JWT validation |
| `vuln/04-ssrf` | Server-side request forgery (SSRF) |
| `vuln/05-mass-assignment` | Mass assignment |
| `vuln/06-rate-limiting` | Missing rate limiting (brute force) |
| `vuln/07-function-level-authorization` | Broken function level authorization |
| `vuln/08-actuator-misconfiguration` | Security misconfiguration (exposed Actuator) |
| `vuln/09-improper-inventory-management` | Improper inventory management (forgotten old API version) |
| `vuln/10-business-flow-abuse` | Unrestricted access to a sensitive business flow (referral abuse) |
| `vuln/11-unsafe-api-consumption` | Unsafe consumption of APIs (trusting an external service) |

The attack request is in each [write-up](writeups).

## Stack

Java 21, Spring Boot, Spring Data JPA and H2. Tests use JUnit and MockMvc, and Semgrep will run in GitHub Actions.

## Why this project

Finding a flaw is half of the job. I want to practise the other half too: understanding why the code allows it, fixing the cause and making sure it doesn't come back.
