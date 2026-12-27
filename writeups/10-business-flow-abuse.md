# Unrestricted Access to a Sensitive Business Flow (Referral Abuse)

**Category:** [API6:2023 Unrestricted Access to Sensitive Business Flows](https://owasp.org/API-Security/editions/2023/en/0xa6-unrestricted-access-to-sensitive-business-flows/) (OWASP API Security Top 10), CWE-799 (Improper Control of Interaction Frequency).

**Impact:** One user automates the "invite a friend" flow with fake accounts and gives themselves as many credits as they want.

There is no broken line of code in this one. Every request is valid, every
answer is a `201` and every feature does what it was written to do. What is
missing is a **business rule**: I had an idea of how invites should be used, but
that idea was only in my head and not in the code.

If unlimited credits were fine for the business, this would not even be a
vulnerability. It is one because it breaks how the feature is meant to work.

## The vulnerable code

Each user has a random invite code. When someone registers with that code, the
person who invited them earns 10 credits:

```java
@Transactional
@PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
public void registerUser(@RequestBody RegisterRequest registerRequest) {
    User friendCodeUser = null;
    // ... name check ...
    if (registerRequest.inviterCode() != null) {
        friendCodeUser = userRepository.findByFriendCode(registerRequest.inviterCode())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid inviter code"));
    }
    // ... create and save the new user ...
    if (friendCodeUser != null) {
        friendCodeUser.addCredits();   // +10, every single time
    }
}
```

The code is random, a wrong code is rejected, and the user and the credits are
saved in the same transaction. All of that is correct. But nothing asks **how
many times** the same person can be rewarded.

## The attack

`alice` wants 1000 credits and has no friends to invite, so she invents 100.
I sent one registration to Burp Intruder and marked only the number in the name,
because a repeated name returns `409`:

```http
POST /api/register HTTP/1.1
Host: localhost:8080
Content-Type: application/json

{"name":"friend§0§","password":"pass","inviterCode":"<alice's code>"}
```

![Intruder set up with the numbers 1 to 99 as payload](images/business-flow-intruder.png)

Intruder first sends the request as it is (`friend0`) and then the numbers 1 to
99. That makes 100 accounts, all accepted:

![Every registration returns 201](images/business-flow-attack.png)

![alice goes from 0 to 1000 credits](images/business-flow-credits.png)

The same attack without Burp:

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/login -H 'Content-Type: application/json' \
  --data '{"name":"alice","password":"letmein"}')
CODE=$(curl -s localhost:8080/api/me -H "Authorization: Bearer $TOKEN" \
  | grep -o '"friendCode":"[^"]*' | cut -d'"' -f4)

for i in $(seq 1 100); do
  curl -s -o /dev/null -w "friend$i -> HTTP %{http_code}\n" -X POST localhost:8080/api/register \
    -H 'Content-Type: application/json' \
    --data "{\"name\":\"friend$i\",\"password\":\"pass\",\"inviterCode\":\"$CODE\"}"
done

curl -s localhost:8080/api/me -H "Authorization: Bearer $TOKEN"
```

### Why the login limit does not help

The [brute force fix](06-rate-limiting.md) counts **failed logins** per
`name + IP`. Here nothing fails, it is a different endpoint, and every account
has a new name, so every request would start a new counter anyway.

| | Brute force (flaw 6) | Referral abuse (this one) |
|---|---|---|
| Requests | Wrong until one works | All valid |
| What gives it away | Many `401` in a row | Nothing, only `201` |
| What stops it | A limit on failures | A business rule |

## The business rule

Before touching the code, I wrote down the rule that was missing.

> **BR-01: Invite rewards.** A user earns 10 credits for each new user who
> registers with their code, up to a maximum of **3** invited users. After that,
> the code is rejected.

| Case | Given | When | Then |
|---|---|---|---|
| 1. First friend | alice has invited 0 users | someone registers with her code | `201`, alice has 10 credits and 2 invites left |
| 2. Last friend allowed | alice has invited 2 users | someone registers with her code | `201`, alice has 30 credits and 0 invites left |
| 3. Over the limit | alice has invited 3 users | someone registers with her code | `400`, no account is created and alice still has 30 credits |
| 4. Unknown code | no user has that code | someone registers with it | `400`, no account is created |
| 5. No code | any situation | someone registers without a code | `201`, nobody earns credits |
| 6. At the same time | alice has invited 0 users | 20 people register with her code at once | exactly 3 get `201`, and alice has 30 credits |

Case 6 is the one that is easy to forget, and the most interesting to fix.

## The fix

**1. The rule lives in the entity.** The counter and the credits change in the
same method, so nobody can be paid without being counted:

```java
private static final int MAX_INVITES = 3;
private static final int CREDITS_PER_INVITE = 10;

@Column(check = @CheckConstraint(constraint = "invited_friends <= " + MAX_INVITES))
private int invitedFriends;

public void rewardInvite() {
    this.invitedFriends += 1;
    this.credits += CREDITS_PER_INVITE;
}

public boolean canInvite() {
    return this.invitedFriends < MAX_INVITES;
}
```

The `CHECK` is a second barrier: even if some future code forgets to call
`canInvite()`, the database refuses a fourth friend.

**2. The limit is checked before creating anything:**

```java
if (!friendCodeUser.canInvite()) {
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
        "Inviter has reached the maximum number of invites");
}
```

**3. The inviter's row is locked while it is being used:**

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
public Optional<User> findByFriendCode(String friendCode);
```

The same attack now stops at the third account, and alice stays at 30 credits:

![Three 201 responses, then only 400](images/business-flow-fixed.png)

![alice goes from 0 to 30 credits and has no invites left](images/business-flow-credits-fixed.png)

### Why `@Transactional` is not enough

`@Transactional` means that everything is saved or nothing is. It does **not**
make requests wait for each other, so two of them can read the same old value:

```
Request A: reads alice, 2 friends
Request B: reads alice, 2 friends      (A has not saved yet)
Request A: 2 < 3, saves 3
Request B: 2 < 3, saves 3              (and overwrites A)
```

With the lock, B cannot read alice's row until A has finished, and then it reads
3 and is rejected. The lock is released when the transaction ends, so the two
work together. I sent 20 registrations at once to compare:

| | Accepted | Rejected | Credits | Friends counted |
|---|:---:|:---:|:---:|:---:|
| Without `@Lock` | 20 | 0 | 20 | 2 |
| With `@Lock` | 3 | 17 | 30 | 3 |

Without the lock all 20 got in, and the counter only noticed 2 of them. The
exact numbers change on each run, but the limit cannot be trusted.

### Why not a limit per IP

A limit per IP would punish the wrong people. A family or a whole student
residence can share one IP, while an attacker can change theirs. The rule per
inviter does not care how many IPs or accounts the script uses: the reward stops
at 30.

## What is still possible

The fix limits the reward. It does not prove that a friend is real, so an
attacker can still:

- **Get 30 credits for free** with three fake friends. The damage now has a
  ceiling, but it is not zero.
- **Create thousands of accounts.** Registration itself is still open. Each fake
  account also has its own code and its own 30 credits, which would matter a lot
  if credits could ever be transferred.

In a real application I would verify an email or a phone number with a code
before giving any credits, so that each fake friend has a cost. That is out of
the scope of this project, but it is the next layer.

## The test

The test invites three friends, tries a fourth and then checks the balance.
Checking the `400` alone would not prove that no extra credits were given:

```java
@Test
void inviterIsOnlyRewardedForThreeFriends() throws Exception {
    userRepository.save(new User("inviter", "pass"));
    String inviterCode = userRepository.findByName("inviter").get().getFriendCode();

    for (int i = 1; i <= 3; i++) {
        registerFriend("friend" + i, inviterCode)
                .andExpect(status().isCreated());
    }
    registerFriend("friend4", inviterCode)
            .andExpect(status().isBadRequest());

    // Read the user again: the first object does not see the new credits
    assertEquals(30, userRepository.findByName("inviter").get().getCredits());
    assertTrue(userRepository.findByName("friend4").isEmpty());
}
```

On the vulnerable branch it fails with `Status expected:<400> but was:<201>`, and
on `main` it passes. It walks through cases 1 to 3. The simultaneous case
was checked by hand with the 20 parallel requests above.

## What I learned

- **Code can be correct and still be vulnerable.** The problem was having a
  business rule and not writing it in the code. No scanner looking for bad
  lines would find it, because there is no bad line.
- **Ask "what if someone does this 1000 times?"** It is a good question for any
  feature that gives something away.
- **A transaction is not a queue.** I thought `@Transactional` would stop two
  registrations from reading the same counter. It does not. It needs a lock, and
  the lock has to be on the *read*.
- **Reject early.** Accepted requests take more than 50 ms and rejected ones
  about 4 ms, because the limit is checked before BCrypt, which is slow on
  purpose. An attacker over the limit costs the server almost nothing.
- **Error messages can leak too.** While testing, I had Spring configured to show
  every exception message, and a `500` answered with the full SQL statement.
  `spring.mvc.problemdetails.enabled=true` shows the messages I write and keeps
  the internal ones hidden.
