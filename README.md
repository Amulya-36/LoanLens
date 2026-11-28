# LoanLens

[![CI](https://github.com/Amulya-36/LoanLens/actions/workflows/ci.yml/badge.svg)](https://github.com/Amulya-36/LoanLens/actions/workflows/ci.yml)

A role-based loan application system. Customers check what they can borrow
before they apply, and loan officers review the applications.

![Login page](docs/images/login-page.png)

## Tech stack

Java 17 · Spring Boot 4.x · Spring Security + JWT · JPA/Hibernate ·
MySQL · Maven · Swagger/OpenAPI · JUnit 5 + Mockito · GitHub Actions ·
Bootstrap 5 (plain HTML/CSS/JS front end)

## Features

- Register, log in, refresh token (rotated) and log out
- Customer profile (age, income, employment type, existing EMIs)
- Credit score calculated from the profile
- Eligibility check with EMI, maximum affordable amount and clear reasons
- Apply for a loan (one pending application per product)
- Officers approve or reject applications, with remarks on rejection
- Officers create loan products

## Business rules

- Total monthly EMIs may not go above 50% of monthly income
- Age + tenure in years may not go above 65
- Credit score must reach the product minimum

## Security

- Passwords are stored hashed (BCrypt), and logins return a JWT access token (15 minutes)
- A refresh token (7 days) that is rotated on every refresh
- Role-based access: CUSTOMER, OFFICER; public pages and `/auth/**` need no login

## Screenshots

### Customer

| Profile | Check eligibility |
|---|---|
| ![Profile](docs/images/profile-page.png) | ![Check eligibility](docs/images/eligibility-check-page.png) |

| My applications | Register |
|---|---|
| ![My applications](docs/images/my-applications-page.png) | ![Register](docs/images/register-page.png) |

### Officer

| Pending | Approved | Rejected |
|---|---|---|
| ![Pending](docs/images/officer-pending-applications-page.png) | ![Approved](docs/images/officer-approved-applications-page.png) | ![Rejected](docs/images/officer-rejected-applications-page.png) |

## Run it locally

1. Install Java 17 and MySQL, then create a database: `CREATE DATABASE loan_db;`
2. Copy `src/main/resources/application-example.properties` to
   `src/main/resources/application.properties` and fill in your own
   MySQL username, password and a random `jwt.secret`
   (generate one with `openssl rand -base64 48`).
3. Start the app: `./mvnw spring-boot:run`
4. Open http://localhost:8080

## Run the tests

`./mvnw -B clean test` (181 tests, in-memory H2 database, so MySQL is not needed)

More detail in [docs/TESTING_NOTES.md](docs/TESTING_NOTES.md).

## Demo logins

- Customer: register a new account on the front page.
- Officer: register, then run
  `UPDATE users SET role='OFFICER' WHERE username='your-username';`
  in MySQL (database `loan_db`), then log in again. Register always creates a
  CUSTOMER on purpose, so nobody can make themselves an officer.

## API documentation (Swagger UI)

Start the app and open http://localhost:8080/swagger-ui/index.html.
Log in with `POST /auth/login`, click **Authorize**, paste the `accessToken`,
and try the other endpoints.

![Swagger UI](docs/images/swagger-ui.png)

## Postman collection

Import `docs/postman/LoanLens.postman_collection.json` into Postman.
Run **Register** and **Login**, copy the `accessToken` from the login response,
and use it as a Bearer token in the Authorization tab of the other requests.

## API endpoints

| Area | Endpoint | Role |
|---|---|---|
| Auth | POST /auth/register, /login, /refresh, /logout | public |
| Profile | GET, PUT /api/customer/profile | CUSTOMER |
| Loans | POST /api/loans/eligibility, /apply · GET /api/loans/my | CUSTOMER |
| Products | GET /api/products, /api/products/{id} | logged in |
| Products | POST /api/products | OFFICER |
| Review | GET /officer/applications, /officer/applications/pending · PUT /officer/applications/{id}/review | OFFICER |

## License

MIT