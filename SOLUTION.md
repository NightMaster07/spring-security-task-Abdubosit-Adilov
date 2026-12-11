# Spring Security practice solution

Requires JDK 17+ and Maven 3.6.3+. The starter targeted Java 21; this solution uses Java 17 for wider compatibility and also runs on Java 21.

```bash
mvn test
ADMIN_PASSWORD='choose-a-strong-password' mvn spring-boot:run
```

Initial username is `admin` (override with `ADMIN_USERNAME`). The bootstrap account is created only when the users table is empty and `ADMIN_PASSWORD` is provided. No password is shipped in source. Set the environment variable for first startup, then remove it on subsequent starts. Do not leave bootstrap credentials configured if intentional deletion of all accounts should persist.

Default storage is a persistent H2 database in `./data`. For multiple application instances, use the same PostgreSQL database:

```bash
export DB_URL='jdbc:postgresql://localhost:5432/university'
export DB_USERNAME='university'
export DB_PASSWORD='your-database-password'
```

Create the database beforehand. Tables and the three roles are initialized at startup. Run the first initialization/bootstrap with one instance, then start additional instances; startup seeding is not designed for concurrent first initialization. Each HTTP request loads current credentials and roles from the database, without sessions or a user cache. Completed user creation, deletion, password changes and role changes therefore apply to subsequent requests on every instance connected to that database.

## Access rules

| Endpoint | GET | POST | PUT /{id} | DELETE /{id} |
| --- | --- | --- | --- | --- |
| `/api/admin/users` | ADMIN | ADMIN | ADMIN | ADMIN |
| `/api/students` | Any authenticated user | ADMIN | ADMIN, PROFESSOR | ADMIN |
| `/api/courses` | Public | ADMIN | ADMIN | ADMIN |

GET supports both the collection and `/{id}`. Account management is separate from student records. The assignment's “update users” statement is interpreted as updating student records: its explicit restriction that all admin account endpoints are ADMIN-only takes precedence for credentials and role assignment. Professors cannot grant themselves roles or modify credentials.

Users and roles have a many-to-many join table with foreign keys and a composite primary key. Username and role name are unique and non-null. Passwords are BCrypt hashes and are never included in API responses. Account PUT replaces username, password and roles. Resources expose `id` and `name`; account responses expose `id`, `username` and `roles`.

## Examples

```bash
# Public course listing
curl http://localhost:8080/api/courses

# Create a login account (replace the example admin password)
curl -u 'admin:choose-a-strong-password' -H 'Content-Type: application/json' \
  -d '{"username":"professor","password":"professor123","roles":["PROFESSOR"]}' \
  http://localhost:8080/api/admin/users

# Create and update a student record
curl -u 'admin:choose-a-strong-password' -H 'Content-Type: application/json' \
  -d '{"name":"Alice"}' http://localhost:8080/api/students
curl -u 'professor:professor123' -X PUT -H 'Content-Type: application/json' \
  -d '{"name":"Alice Smith"}' http://localhost:8080/api/students/1
```

Successful creation returns 201 with a Location header; deletion returns 204. Missing records return 404, invalid input 400, duplicate usernames 409, missing/invalid credentials 401, and insufficient permissions 403. Usernames and resource names allow up to 100 characters. Passwords require at least 8 characters and at most 72 UTF-8 bytes because of BCrypt's input limit.

This is a stateless HTTP Basic API intended for clients explicitly supplying the Authorization header. Use HTTPS outside local development. CSRF is disabled for this API; browser applications using automatically sent Basic credentials need CSRF protection enabled or a different authentication setup.

## Verification

`SecurityIntegrationTest` contains 48 parameterized access checks plus database authentication lifecycle, password hashing, validation, duplicate username, and account privilege escalation tests. Mock users exercise the authorization matrix; actual Basic headers exercise database authentication and changes to credentials and roles.

The implementation environment had Java 17 but no Maven, and DNS resolution for Maven Central failed. Tests are included but have not been executed here. Run `mvn test` before submission.

References: [Spring Security username/password authentication](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/).
