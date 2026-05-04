# Products API — Challenge Meli

A high-performance REST API for managing product catalogs with popularity ranking, rate limiting, idempotency, and async processing.

---

## 🎯 API Functions

### Core Endpoints

| Method | Endpoint | Purpose | Async |
|--------|----------|---------|-------|
| **POST** | `/api/v1/products` | Create new product | ✓ |
| **GET** | `/api/v1/products` | List products (paginated, ranked by weight) | ✗ |
| **GET** | `/api/v1/products/{sku}` | Get product by SKU | ✓ weight increment |
| **PUT** | `/api/v1/products/{sku}` | Update product | ✓ |
| **PATCH** | `/api/v1/products/{sku}/pause` | Pause product sales | ✓ |
| **GET** | `/api/v1/requests/{requestId}` | Track async operation status | ✗ |

### Key Features

- **Weight/Popularity Ranking** — Products ranked by popularity; weight incremented asynchronously on each view
- **Idempotency** — Mutation endpoints support `Idempotency-Key` header; safe retries with cached responses
- **Rate Limiting** — Token bucket algorithm: 100 req/sec, 3000 req/min per client
- **Async Processing** — Long operations (create, update) return 202 Accepted; client polls request status
- **RSQL Filtering** — Rich query language for searching: `?filter=price>100;stock>=10`

---

## ⚠️ Error Handling

All errors return this JSON structure:
```json
{
  "success": false,
  "data": null,
  "message": "Error description"
}
```

### HTTP Status Codes

| Status | Exception | Scenario |
|--------|-----------|----------|
| **400** | `ValidationException` | Invalid input (missing fields, bad RSQL) |
| **404** | `ProductNotFoundException` | Product doesn't exist |
| **409** | `ProductAlreadyActiveException`, `DataIntegrityViolationException` | SKU already active; concurrent modification |
| **422** | `IdempotencyConflictException` | Idempotency key already locked |
| **429** | Rate limit exceeded | Token bucket depleted |
| **503** | `TaskRejectedException` | Async queue full |
| **500** | Generic `Exception` | Unexpected error |

### Exception Hierarchy

All domain exceptions extend `DomainException`:
- `ValidationException`
- `ProductNotFoundException`
- `ProductAlreadyActiveException`
- `IdempotencyConflictException`
- `TaskRejectedException`
- Database & framework exceptions mapped via `GlobalExceptionHandler`

---

## 🏗️ Architecture Highlights

### Design Principles

**Domain-Driven Design (DDD)**
- Domain layer decoupled from framework (ports & adapters)
- Business logic in services, not controllers
- Clear separation: domain → application → infrastructure

**SOLID Principles**
- **S**ingle Responsibility: ProductRepository only handles persistence
- **O**pen/Closed: New use cases extend interfaces, don't modify existing code
- **L**iskov Substitution: All implementations satisfy their contracts
- **I**nterface Segregation: Small, focused interfaces (RankProductUseCase does one thing)
- **D**ependency Inversion: High-level modules depend on abstractions, not concretions

### Critical Patterns

#### 1. Idempotency with Pessimistic Locking
```
Request with Idempotency-Key
  → Check idempotency_key table (indexed)
  → Acquire SELECT FOR UPDATE lock
  → Create ProductRequest
  → Cache response
  → Release lock (transaction end)

Retry with same key:
  → Cache hit → return 202 with same requestId (zero processing)
```

#### 2. Async Processing with TransactionSynchronization
```
Controller delegates to CreateProductService
  → Save ProductRequest (status=PENDING)
  → Register afterCommit() callback
  → Return 202 Accepted immediately

[Transaction commits]
  → afterCommit fires in thread pool
  → Update ProductRequest status → PROCESSING
  → Execute business logic (create/reactivate product)
  → Update ProductRequest status → COMPLETED
```

**Benefit:** No blocking I/O on main request thread. Client polls `/api/v1/requests/{requestId}` for status.

#### 3. Rate Limiting (Token Bucket)
```
Per-client buckets stored in:
  - ConcurrentHashMap (hot-path, in-memory)
  - SQLite (persistence across restarts)

Two windows tracked:
  - Per-second bucket (100 tokens)
  - Per-minute bucket (3000 tokens)

Consumption is atomic: both windows must have tokens for request to proceed.
```

#### 4. Weight Ranking (Async Increment)
```
GET /api/v1/products?page=0&size=10
  → Query products (ordered by weight DESC)
  → Return 200 OK immediately
  → [afterCommit, fire-and-forget] increment weight for each product in result

GET /api/v1/products/{sku}
  → Return product
  → [afterCommit] increment weight for this product

Popular products naturally bubble to the top in future searches.
```

### Technology Stack

| Component | Technology |
|-----------|------------|
| **Runtime** | Java 21 |
| **Framework** | Spring Boot 3.3.x |
| **ORM** | JPA/Hibernate |
| **Database** | SQLite (H2 for tests) |
| **Async** | @Async + ThreadPoolExecutor |
| **Validation** | Bean Validation (@NotBlank, @NotNull) |
| **Filtering** | RSQL parser (cqrs-api-library) |
| **Migrations** | Flyway |

### Package Structure

```
src/main/java/com/hackerrank/sample/
├── domain/                    # Core business logic
│   ├── model/                 # Product, ProductRequest entities
│   ├── port/
│   │   ├── in/                # UseCase interfaces
│   │   └── out/               # Repository, IdempotencyLock ports
│   └── exception/             # Domain exceptions
├── application/service/       # Use case implementations
├── infrastructure/
│   ├── persistence/           # JPA repositories, adapters
│   ├── web/                   # Controllers, exception handler
│   └── ratelimit/             # Token bucket implementation
└── shared/                    # DTOs, mappers
```

### Database

**SQLite with JPA/Hibernate**

Tables:
- `product` — SKU, name, price, stock, status, weight, version (optimistic lock), timestamps
- `product_request` — requestId, idempotencyKey, operationType, status, payload, errorMessage
- `idempotency_key` — key, locked, expiresAt (for locking mechanism)

Indexes on:
- `product.sku` (unique)
- `product.weight DESC` (ranking queries)
- `idempotency_key.key` (lock lookups)

---

## 📊 Performance

| Operation | Complexity | Notes |
|-----------|-----------|-------|
| Rate limit check | **O(1)** | ConcurrentHashMap lookup |
| Create product | **O(1)** | Pessimistic lock on small idempotency table |
| List products | **O(n log n)** | Sorted by weight DESC; pagination via LIMIT/OFFSET |
| Get by SKU | **O(1)** | Index on SKU; weight increment async |
| Idempotency lookup | **O(1)** | Index on idempotency_key table |

---

## 📝 Documentation

- **API Specification** → `documentation/API.md`
- **Architecture & Design Patterns** → `documentation/ARCHITECTURE.md`
- **Postman Collection** → `documentation/postman_collection.json`
- **Challenge Requirements** → `documentation/Challenge.md`

---

## ✅ Testing

**Integration Tests**: 60 test cases covering:
- Happy path (create, get, update, pause)
- Edge cases (idempotency, rate limiting, TOCTOU races, queue overflow)
- Error paths (validation, not found, conflicts)

Run tests: `mvn test`

Results: See `target/customReports/result.txt`

---

**Built with ❤️ for the Meli Challenge**
