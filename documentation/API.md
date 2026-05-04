# API Documentation — Challenge Meli

Base URL: `http://localhost:8080/api/v1`

---

## Product Endpoints

### 1. Create Product
**POST** `/products`

Creates a new product. Operation is **asynchronous** and **idempotent**.

**Headers:**
```
Content-Type: application/json
Idempotency-Key: {unique-key}  (required for idempotency)
X-Api-Key: {api-key}           (optional, for auth/rate limiting)
```

**Request Body:**
```json
{
  "sku": "PROD-001",
  "userId": "user-123",
  "name": "Product Name",
  "description": "Product description",
  "price": 99.99,
  "stock": 100
}
```

**Response (202 Accepted):**
```json
{
  "success": true,
  "data": {
    "requestId": "550e8400-e29b-41d4-a716-446655440000",
    "idempotencyKey": "key-001",
    "operationType": "CREATE",
    "status": "PENDING",
    "payload": null,
    "errorMessage": null,
    "createdAt": "2026-04-19T10:30:00Z",
    "updatedAt": "2026-04-19T10:30:00Z"
  },
  "message": null
}
```

**Status Codes:**
- `202` — Product creation accepted, processing asynchronously
- `400` — Validation error (missing required fields)
- `409` — SKU already exists as ACTIVE or idempotency key conflict
- `422` — Idempotency key already being processed
- `503` — Async queue full, retry later

---

### 2. Get All Products (with Weight Ranking)
**GET** `/products`

Retrieves paginated list of products **ordered by weight (popularity) descending**.

**Query Parameters:**
```
page=0        (default: 0) — page number (0-indexed)
size=10       (default: 10) — items per page (max: 100)
filter=...    (optional) — RSQL filter expression
sort=weight:desc  (default) — sort order
```

**RSQL Filter Examples:**
```
filter=price>50
filter=price<100;name==*Product*
filter=stock>=10;status==ACTIVE
```

**Response (200 OK):**
```json
{
  "success": true,
  "data": [
    {
      "id": "550e8400-e29b-41d4-a716-446655440000",
      "sku": "PROD-001",
      "name": "Product Name",
      "description": "Description",
      "price": 99.99,
      "stock": 100,
      "userId": "user-123",
      "status": "ACTIVE",
      "weight": 42,
      "version": 1,
      "createdAt": "2026-04-19T10:30:00Z",
      "updatedAt": "2026-04-19T10:35:00Z"
    }
  ],
  "message": null
}
```

**Status Codes:**
- `200` — Success
- `400` — Invalid pagination or RSQL filter
- `429` — Rate limit exceeded

---

### 3. Get Product by SKU
**GET** `/products/{sku}`

Retrieves a single product by SKU. **Weight is incremented asynchronously**.

**Response (200 OK):**
```json
{
  "success": true,
  "data": {
    "id": "550e8400-e29b-41d4-a716-446655440000",
    "sku": "PROD-001",
    "name": "Product Name",
    "price": 99.99,
    "stock": 100,
    "weight": 42,
    "status": "ACTIVE",
    "createdAt": "2026-04-19T10:30:00Z",
    "updatedAt": "2026-04-19T10:35:00Z"
  },
  "message": null
}
```

**Status Codes:**
- `200` — Product found
- `404` — Product not found
- `429` — Rate limit exceeded

---

### 4. Update Product
**PUT** `/products/{sku}`

Updates an existing product. Operation is **asynchronous**.

**Request Body:**
```json
{
  "sku": "PROD-001",
  "userId": "user-123",
  "name": "Updated Name",
  "description": "Updated description",
  "price": 109.99,
  "stock": 95
}
```

**Response (202 Accepted):**
```json
{
  "success": true,
  "data": {
    "requestId": "550e8400-e29b-41d4-a716-446655440001",
    "operationType": "UPDATE",
    "status": "PENDING"
  },
  "message": null
}
```

**Status Codes:**
- `202` — Update accepted, processing asynchronously
- `400` — Validation error
- `404` — Product not found
- `409` — Concurrent modification (optimistic lock conflict)
- `503` — Async queue full

---

### 5. Pause Product
**PATCH** `/products/{sku}/pause`

Pauses a product (prevents sales). Status changes from ACTIVE to PAUSED.

**Request Body:**
```json
{}
```

**Response (202 Accepted):**
```json
{
  "success": true,
  "data": {
    "requestId": "550e8400-e29b-41d4-a716-446655440002",
    "operationType": "PAUSE",
    "status": "COMPLETED"
  },
  "message": null
}
```

**Status Codes:**
- `202` — Pause completed
- `404` — Product not found
- `409` — Product not in valid state for pausing

---

## Request Tracking Endpoints

### 6. Get Request Status
**GET** `/requests/{requestId}`

Retrieves the status of an async operation (CREATE, UPDATE, PAUSE).

**Response (200 OK):**
```json
{
  "success": true,
  "data": {
    "requestId": "550e8400-e29b-41d4-a716-446655440000",
    "idempotencyKey": "key-001",
    "operationType": "CREATE",
    "status": "COMPLETED",
    "payload": "{...product JSON...}",
    "errorMessage": null,
    "createdAt": "2026-04-19T10:30:00Z",
    "updatedAt": "2026-04-19T10:30:05Z"
  },
  "message": null
}
```

**Status Values:**
- `PENDING` — Waiting to be processed
- `PROCESSING` — Currently being executed
- `COMPLETED` — Success
- `FAILED` — Error occurred

**Status Codes:**
- `200` — Request found
- `404` — Request not found

---

## Error Response Format

All errors return this structure:

```json
{
  "success": false,
  "data": null,
  "message": "Error description"
}
```

---

## Rate Limiting

**Limits per client (by API-Key or IP):**
- **Per Second:** 100 requests
- **Per Minute:** 3000 requests

**Response when limit exceeded:**
```
HTTP/1.1 429 Too Many Requests
Content-Type: application/json

{
  "success": false,
  "data": null,
  "message": "Rate limit exceeded. Remaining: 5 per second, 2100 per minute"
}
```

---

## Idempotency

All mutation endpoints (POST, PUT, PATCH) support idempotency via `Idempotency-Key` header.

**How it works:**
1. Send request with unique `Idempotency-Key`
2. Server creates idempotency lock, processes request
3. If same key is sent again, server returns **cached response** from first request
4. No duplicate creation, safe to retry

**Example:**
```bash
# First request
curl -X POST http://localhost:8080/api/v1/products \
  -H "Idempotency-Key: create-001" \
  -d '{"sku":"PROD-001",...}'
# Response: 202 Accepted, requestId=abc-123

# Retry with same key
curl -X POST http://localhost:8080/api/v1/products \
  -H "Idempotency-Key: create-001" \
  -d '{"sku":"PROD-001",...}'
# Response: 202 Accepted, requestId=abc-123 (cached, no duplicate creation)
```

---

## Weight/Popularity Ranking

Products are ranked by `weight` (popularity score).

**How weight increases:**
- Each time a product appears in a search result (GET /products, GET /products/{sku}, etc.)
- Increment is **asynchronous** and non-blocking
- Default weight for new products: 0

**Usage:**
```bash
# Get products ordered by popularity (default)
curl http://localhost:8080/api/v1/products?page=0&size=20

# Each product in response has "weight" field
# Higher weight = more popular (appeared in more searches)

# Get details of a popular product (increments its weight)
curl http://localhost:8080/api/v1/products/PROD-001

# After this, PROD-001 will rank higher in searches next time
```

---

## Status Codes Quick Reference

| Code | Meaning |
|------|---------|
| 200 | OK — request successful |
| 202 | Accepted — async operation started |
| 400 | Bad Request — invalid input |
| 404 | Not Found — resource doesn't exist |
| 409 | Conflict — duplicate or concurrent modification |
| 422 | Unprocessable Entity — idempotency key conflict |
| 429 | Too Many Requests — rate limit exceeded |
| 500 | Internal Server Error — unexpected error |
| 503 | Service Unavailable — async queue full |
