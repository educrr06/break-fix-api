# break-fix-api

A small API that is vulnerable on purpose. For each flaw, I show the attack, fix the code and add a test that fails before the fix and passes after it.

> [!WARNING]
> This code is insecure by design. Run it only on your own machine and never expose it to the internet.

**Status:** just started. The table shows what is finished.

| # | Vulnerability | Attack | Fix | Test | Write-up |
|---|---|:---:|:---:|:---:|:---:|
| 1 | Broken object level authorization (reading another user's data) | ⬜ | ⬜ | ⬜ | ⬜ |
| 2 | SQL injection | ⬜ | ⬜ | ⬜ | ⬜ |
| 3 | Broken JWT validation | ⬜ | ⬜ | ⬜ | ⬜ |
| 4 | Server-side request forgery (SSRF) | ⬜ | ⬜ | ⬜ | ⬜ |

## Run it

You need JDK 21. Maven is included through the wrapper.

```bash
git clone https://github.com/educrr06/break-fix-api.git
cd break-fix-api
./mvnw spring-boot:run
```

The API listens on `http://localhost:8080`. Data is kept in memory and resets on every restart.

## Stack

Java 21, Spring Boot, Spring Data JPA and H2. Tests will use JUnit, and Semgrep will run in GitHub Actions.

## Why this project

Finding a flaw is half of the job. I want to practise the other half too: understanding why the code allows it, fixing the cause and making sure it doesn't come back.