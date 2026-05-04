# Arquitectura — Challenge Meli
## Diagrama de Capas

```
┌─────────────────────────────────────────────────────────────┐
│                    CLIENTE (API REST)                        │
└──────────────────────────┬──────────────────────────────────┘
                           │
                           ▼
┌─────────────────────────────────────────────────────────────┐
│         INFRASTRUCTURE LAYER (Web Adapter)                   │
├─────────────────────────────────────────────────────────────┤
│ • Controllers (REST endpoints)                               │
│ • GlobalExceptionHandler (error mapping)                     │
│ • RateLimitInterceptor (rate limiting enforcement)           │
└──────────────────────────┬──────────────────────────────────┘
                           │
                           ▼
┌─────────────────────────────────────────────────────────────┐
│       APPLICATION LAYER (Business Logic)                     │
├─────────────────────────────────────────────────────────────┤
│ • CreateProductService                                       │
│ • UpdateProductService                                       │
│ • GetProductBySkuService + RankProductService (async)        │
│ • PauseProductService                                        │
│ • AsyncProductProcessorImpl (async tasks)                     │
└──────────────────────────┬──────────────────────────────────┘
                           │
       ┌───────────────────┼───────────────────┐
       │                   │                   │
       ▼                   ▼                   ▼
┌─────────────┐  ┌──────────────┐  ┌──────────────────┐
│  DOMAIN     │  │ PERSISTENCE  │  │  RATE LIMIT      │
│  PORTS      │  │  LAYER       │  │  LAYER           │
├─────────────┤  ├──────────────┤  ├──────────────────┤
│ In:         │  │ • Product    │  │ • ClientBuckets  │
│ • UseCase   │  │   Repository │  │ • TokenBucket    │
│   (Create,  │  │ • ProductReq │  │ • RateLimitPort  │
│   Update,   │  │   Repository │  │                  │
│   Pause,    │  │ • Idempotency│  │ Storage:         │
│   Get, Rank)│  │   LockAdapter│  │ • ConcurrentMap  │
│             │  │ • Flyway     │  │ • SQLite (cache) │
│ Out:        │  │   Migrations │  │                  │
│ • Repository│  │              │  │                  │
│ • Processor │  │ Storage:     │  │                  │
│ • Idempotent│  │ • SQLite JPA │  │                  │
│   LockPort  │  │              │  │                  │
└─────────────┘  └──────────────┘  └──────────────────┘
                           │
                           ▼
┌─────────────────────────────────────────────────────────────┐
│              DATABASE (SQLite)                               │
├─────────────────────────────────────────────────────────────┤
│ Tables:                                                      │
│ • product (sku, name, price, stock, status, weight, ...)    │
│ • product_request (requestId, status, payload, ...)         │
│ • idempotency_key (key, locked, expiresAt)                  │
└─────────────────────────────────────────────────────────────┘
```

---

## Flujos Principales

### 1. CREATE Product (Async Processing)
```
POST /api/v1/products
  ↓ (controller)
CreateProductService.process()
  ├─ Validate command
  ├─ Check idempotency cache
  ├─ Acquire lock
  ├─ Create ProductRequest (PENDING)
  ├─ Save to DB (transaction commit)
  └─ [afterCommit] asyncProductProcessor.processCreate()
       ├─ Update status → PROCESSING
       ├─ Create/Reactivate product
       ├─ Save product
       └─ Update status → COMPLETED
```

### 2. GET Products with Weight Ranking
```
GET /api/v1/products?page=0&size=10
  ↓ (controller)
GetProductStockService.process()
  ├─ Query products ordered by weight DESC
  ├─ Apply pagination
  ├─ Return product list
  └─ [afterCommit, async] rankProductService.recordProductView()
       └─ Increment weight for each product in result
```

### 3. Rate Limiting (Token Bucket)
```
HTTP Request arrives
  ↓ (RateLimitInterceptor)
ClientBuckets.tryConsume()
  ├─ Check perSecondBucket (100 req/s)
  └─ Check perMinuteBucket (3000 req/min)
     ├─ Both consume successfully → allow request
     └─ Any fails → reject with 429 Too Many Requests
```

---

## Principios de Diseño

### DDD (Domain-Driven Design)
- **Domain Layer:** Pure business logic, no framework dependencies
- **Application Layer:** Use cases as services, orchestration
- **Infrastructure Layer:** Adapters (DB, HTTP, cache, messaging)

### SOLID
- **S**: Each class has single responsibility (ProductRepository only handles persistence)
- **O**: Open for extension (RankProductUseCase added without modifying existing services)
- **L**: All implementations match their contracts (ProductRepository interchangeable)
- **I**: Small, specific interfaces (RankProductUseCase does only view recording)
- **D**: High-level modules depend on abstractions, not concrete implementations

### Key Patterns
- **Async Processing:** TransactionSynchronization.afterCommit() for non-blocking operations
- **Idempotency:** Pessimistic locking on idempotency keys, cached result replay
- **Rate Limiting:** Token bucket algorithm with concurrent hash map + SQLite persistence
- **Event Sourcing (implicit):** ProductRequest tracks state transitions (PENDING → PROCESSING → COMPLETED)

---

## Technology Stack

| Component | Technology |
|-----------|------------|
| Runtime | Java 21 |
| Framework | Spring Boot 3.3.x |
| ORM | JPA/Hibernate |
| Database | SQLite (H2 for tests) |
| Validation | Bean Validation |
| Query | RSQL parser for filtering |
| Testing | JUnit 4 + Spring Test |
| Async | @Async + ThreadPoolExecutor |

---

## Data Flow Example: POST Create Product

```
1. Client sends: POST /api/v1/products + Idempotency-Key
                 ↓
2. Controller receives request
   ├─ RateLimitInterceptor checks quota (blocks if exceeded)
   ├─ GlobalExceptionHandler ready to catch errors
   └─ Controller delegates to CreateProductService
                 ↓
3. CreateProductService.validate()
   ├─ Check command not null
   ├─ Check idempotencyKey not empty
   └─ Check sku not empty
                 ↓
4. CreateProductService.process()
   ├─ Check idempotency cache (findByIdempotencyKey)
   │   └─ If cached, return cached result (idempotent response)
   ├─ Acquire pessimistic lock (tryAcquire)
   │   └─ SELECT FOR UPDATE on idempotency_key table
   ├─ Check if product exists (findBySku)
   │   ├─ If ACTIVE → throw ProductAlreadyActiveException → 409
   │   └─ Else → proceed with REACTIVATE operation type
   ├─ Create ProductRequest (status=PENDING)
   ├─ Save ProductRequest to DB
   └─ Register TransactionSynchronization.afterCommit()
                 ↓
5. Transaction commits
   └─ afterCommit fires:
      AsyncProductProcessorImpl.processCreate(requestId)
        ├─ Run in thread pool (productTaskExecutor)
        ├─ Update ProductRequest status → PROCESSING
        ├─ Create/Reactivate product in DB
        ├─ Update ProductRequest status → COMPLETED
        ├─ Release idempotency lock
        └─ [async, fire-and-forget]
                 ↓
6. Controller returns 202 Accepted (before async completes)
   ├─ Response includes ProductRequest with requestId
   └─ Client can poll GET /api/v1/requests/{requestId} for status
```

---

## Error Handling

GlobalExceptionHandler maps domain exceptions to HTTP status codes:

| Exception | HTTP Status | Meaning |
|-----------|------------|---------|
| ProductNotFoundException | 404 | Product doesn't exist |
| ProductAlreadyActiveException | 409 | Product already active |
| IdempotencyConflictException | 422 | Idempotency key already locked |
| ValidationException | 400 | Invalid input |
| TaskRejectedException | 503 | Async queue full |
| OptimisticLockingFailureException | 409 | Concurrent modification |
| DataIntegrityViolationException | 409 | Database constraint violation |
| HttpMessageNotReadableException | 400 | Invalid JSON |
| Exception (generic) | 500 | Unknown error |

---

## Performance Considerations

1. **Rate Limiting:** O(1) token bucket check per request
2. **Weight Ranking:** Async increment prevents latency impact
3. **Idempotency:** Pessimistic lock on small idempotency_key table (indexed)
4. **Pagination:** LIMIT/OFFSET with index on (weight DESC)
5. **Async Queue:** Single thread pool executor with configurable capacity (default: 100)
