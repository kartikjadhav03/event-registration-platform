# Event Registration Platform

A backend REST API built with **Java 21 and Spring Boot** that allows users to discover events, organise events, and register for events. It includes JWT-based authentication, role-based authorization, email verification, password reset, and event registration management.

## Features

### Authentication and Security

- User registration with input validation
- Email verification
- JWT-based authentication
- Access and refresh token management
- Refresh token rotation
- Secure password hashing using BCrypt
- Forgot password and reset password functionality
- Role-based authorization
- Stateless Spring Security configuration

### User Management

- View authenticated user profile
- Update user profile
- Admin user listing with pagination
- Role-based access control

### Event Management

- Create, update, and delete events
- Publish and unpublish events
- Cancel events
- Event lifecycle management
- Event ownership validation
- Admin override permissions
- Event listing with pagination and sorting
- Featured events
- Soft deletion

### Event Registration

- Register for published events
- Cancel registrations
- Event capacity management
- Duplicate registration prevention
- Concurrent registration handling
- Registration status management

### API Documentation

- Swagger UI integration
- OpenAPI documentation

## Tech Stack

| Technology | Purpose |
|---|---|
| Java 21 | Programming language |
| Spring Boot 4.1.1 | Backend framework |
| Spring Web MVC | REST API development |
| Spring Security | Authentication and authorization |
| Spring Data JPA | Database operations |
| Hibernate | ORM |
| MySQL | Relational database |
| Redis | Token management |
| JWT | Token-based authentication |
| BCrypt | Password hashing |
| Spring Mail | Email functionality |
| Bean Validation | Request validation |
| Lombok | Boilerplate reduction |
| Springdoc OpenAPI | API documentation |
| JUnit 5 | Unit and integration testing |
| Mockito | Mocking dependencies |
| H2 | Test database |
| Maven | Build and dependency management |
| Docker | Containerization |

## User Roles

The application supports three roles:

- **ADMIN** – Manages users and has administrative access to events.
- **ORGANISER** – Creates and manages owned events.
- **ATTENDEE** – Browses published events and registers for them.

## Project Structure

```text
src
├── main
│   ├── java/com/event_registration_platform
│   │   ├── config
│   │   ├── controller
│   │   ├── dto
│   │   ├── entity
│   │   ├── exception
│   │   ├── repository
│   │   ├── service
│   │   └── util
│   └── resources
│       └── application.properties
└── test
    └── java/com/event_registration_platform
```

## Prerequisites

Install the following before running the application:

- Java 21 or later
- MySQL
- Redis (required for Redis-backed functionality)
- Git

## Getting Started

### 1. Clone the repository

```bash
git clone https://github.com/kartikjadhav03/event-registration-platform.git

cd event-registration-platform
```

### 2. Create the MySQL database

Open MySQL and execute:

```sql
CREATE DATABASE event_registration_db;
```

The application uses the following database configuration:

```text
Database: event_registration_db
Host: localhost
Port: 3306
Username: root
```

### 3. Configure environment variables

The application reads database, email, and JWT credentials from environment variables.

Set the following variables in your terminal:

```bash
export DB_PASSWORD='your_mysql_password'
export MAIL_USERNAME='your_email@gmail.com'
export MAIL_PASSWORD='your_email_app_password'
export JWT_SECRET='your_generated_secret'
```

Generate a strong JWT secret, for example:

```bash
openssl rand -base64 32
```

Use the generated value as `JWT_SECRET`.

**Important:** Never commit actual passwords, email app passwords, JWT secrets, or other credentials to GitHub.

Email configuration is required for email verification and password reset functionality.

### 4. Run the application

On macOS/Linux:

```bash
./mvnw spring-boot:run
```

On Windows:

```bash
mvnw.cmd spring-boot:run
```

The application runs at:

```text
http://localhost:8080
```

### 5. Run automated tests

```bash
./mvnw clean test
```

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
| GET | `/` | Get users with pagination (Admin) |

### Event Management — `/api/events`

| Method | Endpoint | Description |
|---|---|---|
| GET | `/` | Get published events |
| GET | `/{id}` | Get event details |
| GET | `/my` | Get organiser's events |
| POST | `/` | Create an event |
| PUT | `/{id}` | Update an event |
| DELETE | `/{id}` | Delete an event |
| PATCH | `/{id}/publish` | Publish an event |
| PATCH | `/{id}/unpublish` | Unpublish an event |
| PATCH | `/{id}/cancel` | Cancel an event |

### Event Registration — `/api/events`

| Method | Endpoint | Description |
|---|---|---|
| POST | `/{eventId}/registrations` | Register for an event |
| DELETE | `/{eventId}/registrations` | Cancel registration |

## Authentication

The application uses JWT-based authentication.

- Users authenticate using their email and password.
- Successful login returns access and refresh tokens.
- Protected endpoints require a valid access token.
- Refresh tokens are stored securely using SHA-256 hashing.
- Refresh token rotation is implemented.
- Role-based authorization restricts access to protected operations.

Include the access token in the request header:

```text
Authorization: Bearer <access_token>
```

## Swagger API Documentation

After starting the application, access Swagger UI at:

```text
http://localhost:8080/swagger-ui/index.html
```

OpenAPI JSON documentation:

```text
http://localhost:8080/v3/api-docs
```

## Configuration

The main configuration file is:

```text
src/main/resources/application.properties
```

Sensitive values are externalized through environment variables:

| Environment Variable | Purpose |
|---|---|
| `DB_PASSWORD` | MySQL password |
| `MAIL_USERNAME` | Email account |
| `MAIL_PASSWORD` | Email app password |
| `JWT_SECRET` | JWT signing secret |

## Testing

The project includes automated tests for:

- Application context startup
- User service operations
- JWT authentication filter
- JWT utility operations
- Event service operations
- Event registration service operations
- Password reset functionality
- Security authorization
- Concurrent event registration

Run all tests using:

```bash
./mvnw clean test
```

Latest verified test result:

```text
Tests run: 77
Failures: 0
Errors: 0
Skipped: 0
BUILD SUCCESS
```

## Docker

- Multi-stage Dockerfile using Java 21
- Maven-based application build
- Lightweight Java 21 JRE runtime image
- `.dockerignore` to exclude unnecessary build files
- Docker container startup and MySQL database connectivity verified
- Docker Compose setup with MySQL 8.4 and Redis 7; application OpenAPI endpoint verified with HTTP 200
- GitHub Actions CI configured to run Maven clean verify on pushes and pull requests

Build the Docker image:

```bash
docker build -t event-registration-platform .
```

## Future Improvements

- Production-specific configuration and deployment

## Author

**Kartik Jadhav**

GitHub: https://github.com/kartikjadhav03

LinkedIn: https://www.linkedin.com/in/kartik-jadhav-22a0b2246/

Java Backend Developer | Java | Spring Boot | REST APIs | MySQL