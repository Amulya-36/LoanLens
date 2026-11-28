# Testing notes

How LoanLens is tested, and why the tests are written the way they are.
Written so that I can re-read it months later and still understand the project.

## Two words I keep apart

- **The test passes** means the test's check came out as the test expected.
  A test can pass even when the customer is rejected, because the test
  expected the rejection.
- **The customer passes the check** means the business rule says "eligible".

A green build says nothing about whether customers are approved.
It says the code does what each test says it should.

## How to run

```
mvn -B clean test
```

- Runs all 181 tests in about 45 seconds.
- Uses an in-memory H2 database, so MySQL is not needed.
- GitHub Actions (`.github/workflows/ci.yml`) runs the same command on a
  clean machine after every push to `main`.

Only `mvn -B clean test` proves the tests pass. Commands such as
`mvn dependency:tree` also print BUILD SUCCESS, but they never run a test.

## Test configuration

- `src/main/resources/application.properties` holds the real database
  password and JWT secret. It is git-ignored and never used by tests.
- `src/test/resources/application.properties` is committed. It contains
  only fake values: an H2 database (`MODE=MySQL`) and a made-up
  `jwt.secret` that is long enough for the JWT library.
- Because the test file is committed, the tests also run on GitHub's
  machine, which has no real secrets.

## What is tested, layer by layer

| Layer | Test classes | How |
|---|---|---|
| Business rules | `CreditScoreServiceTest`, `EligibilityServiceTest` | Plain unit tests, no Spring |
| Services | `LoanApplicationServiceTest`, `AuthServiceTest`, `RefreshTokenServiceTest`, `CustomerProfileServiceTest`, `LoanProductServiceTest` | Mockito mocks the repositories |
| Security helpers | `JwtUtilTest`, `CustomUserDetailsServiceTest` | Unit tests |
| Controllers | five controller tests | `@WebMvcTest` + MockMvc, security switched off |
| Security rules | `SecurityRulesTest` | Real `SecurityConfig`: checks 401, 403, the public endpoints and that the Swagger paths are public |
| Error JSON | `GlobalExceptionHandlerTest` | Includes the 415 handler |

### Why controller tests switch security off

A controller test should check one thing: that the request is turned into
the right service call and the right HTTP response. If security were on,
every test would also need a valid token. The security rules get their own
test class, `SecurityRulesTest`, which uses the real configuration.

### Why 401 and 403 have no JSON body

Spring Security's filter answers before the request reaches a controller,
so `GlobalExceptionHandler` never sees it. `SecurityRulesTest` therefore
checks only the status code for those two cases.

### The Swagger paths test

`swaggerPathsArePublic` sends a GET to four Swagger paths and checks that the
status is not 401 or 403. It tests the security rule only: in this small test
setup the Swagger library is not started, so the test cannot check that the
page really opens. I checked that by hand in the browser at
`/swagger-ui/index.html`. The test runs four times (one per path), which is
why the total went from 177 to 181.

## Conventions I follow

1. **Baseline data in `@BeforeEach`.** Every test starts from the same valid
   customer, product and application.
2. **Change one thing per test.** If a test changes only the age and fails,
   I know the age rule is the cause.
3. **Work out the expected value by hand** before running the test, then
   write it into the test. Never copy the number the code produced.
4. **Compare `BigDecimal` with `compareTo`**, not `equals`, because
   `new BigDecimal("2.0").equals(new BigDecimal("2.00"))` is `false`.
5. **Break the real code on purpose** once, to confirm the test notices.
   A test that stays green when the rule is broken is worthless.
6. **Write the test first and watch it fail** when adding a rule, then make
   the change that turns it green (done for the Swagger paths).

## Worked example: credit score by hand

Profile: monthly income 60,000, existing EMIs 12,000, age 30, SALARIED.

| Rule | Value | Points |
|---|---|---|
| Start | | 600 |
| Debt ratio 12,000 / 60,000 | 0.20 (not below 0.20, but below 0.40) | +50 |
| Income 60,000 | at least 50,000 | +40 |
| SALARIED | | +30 |
| Age 30 | between 25 and 55 | +20 |
| **Total** | within 300 to 900 | **740** |

The ratio of exactly 0.20 is a deliberate edge case: "below 0.20" is false,
so the customer gets +50, not +100.

## Worked example: the 50% EMI limit

Income 60,000 gives a limit of 30,000 for all EMIs together.
Existing EMIs are 12,000, so a new loan with an EMI of 14,000 gives
12,000 + 14,000 = 26,000, which is under the limit with 4,000 to spare.
The customer passes this check. This is the example on the front page.

Committed EMI means the profile's existing EMI plus the EMIs of all
APPROVED applications. The loan being checked is not part of it.

## Boot 4 specifics

Spring Boot 4 moved some test classes. The imports I use:

- `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`
- `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`
- `org.springframework.test.context.bean.override.mockito.MockitoBean`
- Dependency: `spring-boot-starter-webmvc-test`

Boot 3 tutorials use different packages, so copied imports will not compile.

## Lesson: a dependency conflict that broke 67 tests

Adding the Swagger library (springdoc) made 67 tests fail. The error was
`ClassNotFoundException: ...ToEmptyObjectSerializer`, a missing Jackson class.

- `mvn dependency:tree "-Dincludes=com.fasterxml.jackson.core"` showed
  `jackson-databind` at 2.12.7.1 while `jackson-core` was at 2.21.5.
- The JWT library (`jjwt-jackson`) asked for the old `jackson-databind`, and
  Maven chose it, so the Jackson jars no longer matched.
- Fix: pin one `jackson-databind` version in `dependencyManagement` in
  `pom.xml`, then run `mvn -B clean test` again.

How I found it: read the first and last `Caused by:` lines, then inspect the
dependency tree instead of guessing.

## Known behaviours (not bugs)

- **Duplicate-pending rule:** only a PENDING application blocks a new one for
  the same product. An APPROVED one does not.
- **Integer division in the age rule:** `age + tenureMonths / 12` drops the
  remainder. With age 50, tenure 180 months gives 15 years, total 65, allowed.
  181 months also gives 15 years (181 / 12 = 15), so it is allowed too.
  192 months gives 16 years, total 66, rejected.
- **UI limit bar:** the bar draws the limit at 0.5 for display only. The
  server makes the real decision.

## Not covered yet

- `@DataJpaTest` for the custom repository queries
- End-to-end tests against a real MySQL