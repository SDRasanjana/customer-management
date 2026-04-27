# Customer Management

A full-stack web application for managing customer records, including personal details, contact numbers, addresses, and family relationships. Supports individual CRUD operations and high-volume bulk imports via Excel.

## Features

- **Create & update customers** — name, date of birth, NIC number, mobile numbers, addresses, and family member links
- **Search & paginate** — search customers by name or NIC across paginated results
- **View customer details** — full detail panel with mobile numbers, addresses, and family members
- **Bulk import (Excel .xlsx)** — upload large Excel files to create or upsert thousands of customers at once
- **Embedded database** — H2 running in PostgreSQL-compatible mode; no external database setup needed

## Tech Stack

| Layer    | Technology |
|----------|------------|
| Backend  | Java 17, Spring Boot 3.3.5, Spring Data JPA, H2 |
| Frontend | React 18, Axios |
| Build    | Maven (backend), npm (frontend) |

## Project Structure

```
customer-management/
├── backend/          # Spring Boot REST API
│   ├── src/
│   └── pom.xml
├── frontend/         # React single-page application
│   ├── src/
│   └── package.json
└── db/
    ├── ddl.sql       # Schema definition
    └── dml.sql       # Seed data
```

## Prerequisites

- Java 17+
- Maven 3.8+
- Node.js 18+ and npm

## Getting Started

### 1. Backend

```bash
cd backend
mvn spring-boot:run
```

The API starts on **http://localhost:8080**.

The H2 database file is created automatically at `./db/customerdb`. To customise the path, set the `DB_PATH` environment variable:

```bash
DB_PATH=/path/to/data mvn spring-boot:run
```

### 2. Frontend

```bash
cd frontend
npm install
npm start
```

The React app starts on **http://localhost:3000** and proxies API calls to the backend at `http://localhost:8080/api`.

## API Reference

All endpoints are prefixed with `/api`.

| Method | Endpoint                   | Description                          |
|--------|----------------------------|--------------------------------------|
| GET    | `/customers`               | List customers (paginated, searchable)|
| GET    | `/customers/{id}`          | Get a single customer by ID          |
| POST   | `/customers`               | Create a new customer                |
| PUT    | `/customers/{id}`          | Update an existing customer          |
| POST   | `/customers/bulk/create`   | Bulk-create customers from Excel     |
| POST   | `/customers/bulk/upsert`   | Bulk-create or update from Excel     |

### Query parameters — `GET /customers`

| Parameter | Default | Description                          |
|-----------|---------|--------------------------------------|
| `page`    | `0`     | Zero-based page number               |
| `size`    | `10`    | Number of results per page           |
| `search`  | —       | Filter by customer name or NIC number|

### Customer request body

```json
{
  "name": "Ayesha Perera",
  "dateOfBirth": "1992-04-15",
  "nicNumber": "920415123V",
  "mobileNumbers": ["+94771234567"],
  "addresses": [
    {
      "addressLine1": "12 Lake Road",
      "addressLine2": "Apartment 4B",
      "city": "Colombo",
      "country": "Sri Lanka"
    }
  ],
  "familyMemberIds": [2, 3]
}
```

### Bulk import — Excel format

Upload a `.xlsx` file as `multipart/form-data` with the field name `file`. Each row should contain one customer record. The file size limit is **250 MB**.

The response reports the number of records processed, created, updated, and failed:

```json
{
  "processed": 500,
  "created": 480,
  "updated": 15,
  "failed": 5
}
```

## Database Schema

The application uses five tables:

| Table                    | Description                              |
|--------------------------|------------------------------------------|
| `customers`              | Core customer record (name, DOB, NIC)    |
| `customer_mobile_numbers`| One-to-many mobile numbers per customer  |
| `customer_addresses`     | One-to-many addresses per customer       |
| `cities`                 | Lookup table for city names              |
| `countries`              | Lookup table for country names           |
| `customer_family_members`| Many-to-many self-join for family links  |

SQL scripts for the full schema and seed data are in the `db/` directory.

## Running Tests

### Backend

```bash
cd backend
mvn test
```

### Frontend

```bash
cd frontend
npm test
```
