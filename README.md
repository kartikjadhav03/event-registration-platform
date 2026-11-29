# Event Registration Platform

A backend REST API built with Java and Spring Boot for managing events and handling event registrations. The platform supports role-based access, secure authentication, event lifecycle management, and concurrent registration handling.

## Features

### Authentication and Security
- User registration with email verification
- JWT-based authentication
- Access and refresh token mechanism
- Refresh token rotation
- Secure password hashing using BCrypt
- Forgot password and reset password functionality
- Role-based authorization

### User Management
- Retrieve and update user profile
- Admin-only paginated user listing
- Role-based access control

### Event Management
- Create, update, and delete events
- Publish and unpublish events
- Cancel events
- Event lifecycle management
- Featured events
- Event listing with pagination and sorting
- Organiser ownership validation
- Admin override permissions
- Soft deletion

### Event Registration
- Register for published events
- Cancel registrations
- Prevent duplicate registrations
- Event capacity validation
- Concurrent registration handling using database locking

### Background Processing
- Scheduled event status updates
- Automatic event lifecycle management

## Tech Stack

| Technology | Purpose |
|---|---|
| Java 21 | Programming language |
| Spring Boot 4.1.1 | Backend framework |
| Spring Web MVC | REST APIs |
| Spring Security | Authentication and authorization |
| Spring Data JPA | Database operations |
| Hibernate | ORM |
| MySQL 8.4 | Relational database |
| Redis 7 | Token-related operations |
| JWT | Token-based authentication |
| BCrypt | Password hashing |
| Spring Mail | Email verification |
| Jakarta Validation | Request validation |
| Lombok | Boilerplate reduction |
| Springdoc OpenAPI | API documentation |
| JUnit 5 | Unit and integration testing |
| Mockito | Mock-based testing |
| H2 | Test database |
| Testcontainers | Integration testing |
| Maven | Build management |
| Docker | Containerization |
| GitHub Actions | CI workflow |

## User Roles

| Role | Permissions |
|---|---|
| ADMIN | Manage users and access administrative event operations |
| ORGANISER | Create and manage owned events |
| ATTENDEE | Browse events and manage registrations |

## Project Structure

```text
src/main/java/com/event_registration_platform/
├── config/
├── controller/
├── dto/
├── entity/
├── exception/
├── repository/
├── scheduler/
├── security/
├── service/
└── util/

src/test/java/
└── com/event_registration_platform/
```

## Prerequisites

For running locally:
- Java 21
- MySQL 8.4
- Redis 7
- Maven (or use the included Maven Wrapper)

For Docker:
- Docker Desktop or Docker Engine
- Docker Compose

## Environment Variables

The application uses environment variables for configuration.

| Variable | Description |
|---|---|
| DB_PASSWORD | MySQL root password |
| JWT_SECRET | Secret used for JWT signing |
| MAIL_USERNAME | Email account username |
| MAIL_PASSWORD | Email account password |

Do not commit your actual `.env` file or production credentials.

## Running Locally

### 1. Clone the repository

```bash
git clone https://github.com/kartikjadhav03/event-registration-platform.git
cd event-registration-platform
```

### 2. Create the database

```sql
CREATE DATABASE event_registration_db;
```

### 3. Configure environment variables

Configure the required environment variables before starting the application.

### 4. Run the application

```bash
./mvnw spring-boot:run
```

The application runs on:

```text
http://localhost:8080
```

## Running with Docker Compose

The project includes a multi-stage Dockerfile and Docker Compose configuration for the application, MySQL, and Redis.

### 1. Configure environment variables

Copy the example environment file:

```bash
cp .env.example .env
```

Set the required values in `.env`:

```env
DB_PASSWORD=your_mysql_password
JWT_SECRET=your_jwt_secret
MAIL_USERNAME=
MAIL_PASSWORD=
```

Use a strong, properly configured JWT secret. Keep `.env` private.

### 2. Build and start containers

```bash
docker compose up --build -d
```

### 3. Check running containers

```bash
docker compose ps
```

### 4. View application logs

```bash
docker compose logs -f app
```

### 5. Access the application

The Compose configuration maps host port `8081` to application port `8080`.

```text
http://localhost:8081
```

Swagger UI:

```text
http://localhost:8081/swagger-ui/index.html
```

### 6. Stop containers

```bash
docker compose down
```

To also remove the MySQL data volume:

```bash
docker compose down -v
```

**Warning:** The `-v` option deletes the persisted MySQL volume and its data.

## API Endpoints

### Authentication — `/api/auth`

| Method | Endpoint | Description |
|---|---|---|
| POST | `/register` | Register a new user |
| GET | `/verify` | Verify email |
| POST | `/login` | Authenticate user |
| POST | `/refresh` | Refresh access token |
| POST | `/forgot-password` | Request password reset |
| POST | `/reset-password` | Reset password |

### User Management — `/api/users`

| Method | Endpoint | Description |
|---|---|---|
| GET | `/me` | Get current user profile |
| PUT | `/me` | Update current user profile |
| GET | `/` | Get paginated users (ADMIN) |

### Event Management — `/api/events`

| Method | Endpoint | Description |
|---|---|---|
| GET | `/` | Get published events |
| GET | `/{id}` | Get event details |
| GET | `/my` | Get organiser's events |
| POST | `/` | Create event |
| PUT | `/{id}` | Update event |
| DELETE | `/{id}` | Delete event |
| PATCH | `/{id}/publish` | Publish event |
| PATCH | `/{id}/unpublish` | Unpublish event |
| PATCH | `/{id}/cancel` | Cancel event |

### Event Registration — `/api/events`

| Method | Endpoint | Description |
|---|---|---|
| POST | `/{eventId}/registrations` | Register for an event |
| DELETE | `/{eventId}/registrations` | Cancel registration |

## Authentication

The application uses JWT-based authentication.

- Users authenticate using their credentials.
- The application issues access and refresh tokens.
- Protected endpoints require a valid access token.
- Refresh tokens are stored as SHA-256 hashes.
- Refresh token rotation is implemented.
- Passwords are stored using BCrypt hashing.
- Access to endpoints is controlled through user roles.

For protected endpoints, include the access token:

```http
Authorization: Bearer YOUR_ACCESS_TOKEN
```

## API Documentation

Swagger UI is available at:

```text
http://localhost:8080/swagger-ui/index.html
```

OpenAPI specification:

```text
http://localhost:8080/v3/api-docs
```

When running through Docker Compose, use port `8081` instead.

## Testing

The project includes unit and integration tests using JUnit 5, Mockito, H2, and Testcontainers.

Test coverage includes:
- Authentication and authorization
- User management
- Event management
- Registration functionality
- Concurrent registration handling
- Scheduled event status updates
- Service and repository behaviour

Run tests:

```bash
./mvnw clean test
```

Latest local test result:

```text
Tests run: 97
Failures: 0
Errors: 0
Skipped: 0

BUILD SUCCESS
```

## Continuous Integration

GitHub Actions is configured to run on pushes and pull requests.

The workflow:
- Uses Ubuntu runners
- Sets up Java 21 (Temurin)
- Starts a MySQL 8.4 service
- Uses Maven dependency caching
- Runs `./mvnw clean verify`

The workflow configuration is available in:

```text
.github/workflows/
```

## Future Improvements

- Production deployment
- Additional monitoring and observability
- Further performance optimization

## Author

**Kartik Jadhav**

GitHub: https://github.com/kartikjadhav03

LinkedIn: Add your LinkedIn profile link here
