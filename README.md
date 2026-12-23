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

## Planned stack

Python, FastAPI, SQLite and pytest, with Semgrep running in GitHub Actions.

## Why this project

Finding a flaw is half of the job. I want to practise the other half too: understanding why the code allows it, fixing the cause and making sure it doesn't come back.
