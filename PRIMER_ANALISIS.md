# Primer Análisis — PruebaApi-Limit

## Solicitud original

> Quiero que me hagas un walkthrough explicado de cada modulo como si me enseñaras.
> 2) Identifica decisiones de diseño no obvias que tomamos con esta api y porque.
> 3) Haceme preguntas tipo defensa sobre el codigo y corregi las respuestas.
> 4) Haceme una lista de debilidades, tradeoffs del codigo actual. Y que mejoras (por encima) harias si hubieras tenido mas tiempo de desarrollo.

---

# 1) Walkthrough — módulo por módulo, como si te enseñara

La estructura sigue **DDD + Hexagonal (puertos/adaptadores)**. La regla mental: el dominio no sabe que existe Spring, JPA, ni HTTP. Todo lo de afuera "entra" por puertos.

```
domain/        ← núcleo puro (modelos, puertos, excepciones)
application/   ← casos de uso (orquestan el dominio)
infrastructure/← adaptadores (web, persistencia, async, ratelimit)
shared/        ← DTOs y mappers cross-cutting (no es dominio)
```

### 1.1 `domain/model` — el núcleo
- `Product`, `ProductRequest`: **POJOs inmutables con factory methods** (`create()` para nuevos, `reconstitute()` para hidratar desde DB). Sin anotaciones JPA. No los podés mutar desde afuera.
- `OperationType`, `ProductStatus`, `RequestStatus`: enums del lenguaje del negocio.
- `PageRequest`/`PageResult`: tipos propios para no acoplar el dominio a `org.springframework.data.domain.Pageable`. (Aunque después en `GetProductStockService` esto se rompe — lo señalo en debilidades.)

### 1.2 `domain/port/in` — casos de uso (entrada)
Una interfaz por caso de uso: `CreateProductUseCase`, `UpdateProductUseCase`, `PauseProductUseCase`, `GetProductStockUseCase`, `GetProductBySkuUseCase`, `GetProductRequestUseCase`, `RankProductUseCase`. Es **CQRS-light**: cada acción del usuario es su propio puerto. Esto evita los típicos "service god class".

### 1.3 `domain/port/out` — lo que el dominio necesita del mundo
- `ProductRepository`, `ProductRequestRepository`: persistencia.
- `IdempotencyLockPort`: lock distribuido a nivel app.
- `AsyncProductProcessor`: dispatcher de trabajo en background.

El dominio define la interfaz; infra la cumple. Si mañana cambiás SQLite → Postgres, sólo tocás `infrastructure/persistence`.

### 1.4 `application/service` — orquestadores
- `BaseApplicationService<C,R>`: **template method** con `@Transactional` en `execute()`. Garantiza que `validate()` corre antes de `process()`, dentro de la misma transacción. Cualquier service nuevo hereda y obtiene este contrato gratis.
- `CreateProductService` / `UpdateProductService`: el patrón clave acá es **CQRS asíncrono con outbox-light**:
  1. Si el `Idempotency-Key` ya existe → devolvé el `ProductRequest` cacheado (replay-safe).
  2. Si no → `tryAcquire` el lock (insert en `idempotency_keys`, falla si existe → 422).
  3. Validá precondición (existe el SKU? está activo?).
  4. Persistí `ProductRequest` en estado `PENDING`.
  5. Registrá un `TransactionSynchronization.afterCommit` para disparar el `@Async` **sólo si la transacción commiteó**. Si la TX rollbackea, el async no se dispara — no quedan zombies.
  6. Devolvé 202 Accepted al cliente con el `requestId`. El cliente luego polea `GET /requests/{id}`.
- `PauseProductService`: a propósito **es síncrono** — completa la operación inline y guarda un `ProductRequest` ya en `COMPLETED`. La pausa es una mutación trivial, no justifica la complejidad async.
- `RankProductService`: `@Async` + `@Transactional`. Cada vez que listás productos, dispara fire-and-forget un `incrementWeight` por SKU. El "ranking" se construye de forma eventualmente consistente.
- `GetProductStockService`: lectura paginada. Después del commit, agenda los `recordProductView` para cada producto retornado.

### 1.5 `infrastructure/persistence`
- Entities JPA (`*JpaEntity`) viven separadas del modelo de dominio. Mappers traducen ida/vuelta. Cuesta más código, te paga al desacoplar dominio de Hibernate.
- `IdempotencyLockAdapter`: implementa el lock con la tabla `idempotency_keys` + UNIQUE constraint. `tryAcquire` hace `SELECT FOR UPDATE` y, si no existe, intenta insertar. Si dos hilos compiten, uno gana por la unique constraint → el otro recibe `DataIntegrityViolationException` y devuelve `false`. Incluye un `@Scheduled` que limpia keys expiradas en batches de 1000 con throttle de 100ms para no comerse SQLite.

### 1.6 `infrastructure/ratelimit`
- `TokenBucket`: bucket atómico (CAS sobre `AtomicLong`) con refill basado en ventana fija. Tiene un **boundary guard** de 10ms al borde de la ventana — explico el porqué en decisiones no obvias.
- `ClientBuckets`: dos buckets por cliente, 100/seg y 3000/min. Si pasa el de segundo pero falla el de minuto, **devuelve el token al de segundo** (`refundToken`) — buena consistencia.
- `RateLimitFilter`: `@Order(-100)` para correr antes de todo. Identifica cliente por `X-Api-Key` o IP fallback. Headers `X-RateLimit-*` y `Retry-After`. Eviction de buckets inactivos cada 5 min (los mata si no hubo tráfico en 2 min) para que el `ConcurrentHashMap` no crezca infinito.

### 1.7 `infrastructure/async`
- `AsyncProductProcessorImpl`: el worker. Cada operación abre su propia `@Transactional`, marca `PROCESSING`, hace el trabajo real (`Product.create` o reconstitute para REACTIVATE/UPDATE), persiste, marca `COMPLETED` con `resultPayload`, y libera el lock. En cualquier excepción → `FAILED` + libera el lock. **Always release**.
- `AsyncConfig`: `ThreadPoolTaskExecutor` con core 4 / max 8 / queue 100. La queue full → `TaskRejectedException` → 503 (manejado en `GlobalExceptionHandler`).

### 1.8 `infrastructure/web`
- Controllers finos: parsean, validan superficialmente, llaman al use case, mapean a DTO de respuesta. **No tienen lógica de negocio**.
- `GlobalExceptionHandler`: traduce excepciones de dominio a HTTP. Cubre el espectro: `404`, `409`, `422`, `400`, `503`, `500`. Todo en formato `ApiResponse<T>` uniforme.

### 1.9 `shared/`
- `ApiResponse<T>`: envoltorio uniforme `{success, data, message}`.
- DTOs y mappers que viven entre web y dominio.

---

# 2) Decisiones de diseño NO obvias y por qué

| # | Decisión | Por qué |
|---|---|---|
| 1 | **Create/Update son async (202 Accepted), pero Pause es sync** | Create/Update pueden ser caros (validaciones, reactivaciones, contención por SKU). Pause es un flip de columna — meterlo async sumaría latencia y un poll inútil para el cliente. Pragmatismo > consistencia ciega del patrón. |
| 2 | **`afterCommit` para disparar `@Async` en vez de llamarlo directo** | Si llamás `processCreate()` antes del commit y la TX rollbackea, el worker procesa una request fantasma que no existe en DB → `RequestNotFoundException`. `afterCommit` asegura "la fila existe, ahora andá". |
| 3 | **Idempotency basado en tabla con UNIQUE + lock corto, no Redis** | El stack es SQLite-only. La tabla `idempotency_keys` con `expires_at` actúa como TTL barato; el `@Scheduled` la limpia. Consistente con la restricción "sin servidor externo". |
| 4 | **Boundary guard de 10ms en `TokenBucket`** | En el borde de la ventana (`now - last >= window - 10ms`) rechaza para evitar que dos requests "burst" justo antes del refill consuman 2× la cuota efectiva. Trade: rechazás unos pocos tokens legítimos cerca del borde. |
| 5 | **`refundToken` cuando el bucket de minuto rechaza** | Sin esto, una request rechazada por límite de minuto **igual** consume token de segundo → contás dos veces el rechazo, y un cliente bloqueado por minuto pierde más cuota de la debida cuando recupere. |
| 6 | **`pause-<UUID(sku)>` como idempotency key determinístico para pause** | Pausar el mismo SKU dos veces produce la misma key → la segunda llamada cae en cache, no reprocesa. Idempotencia gratis sin que el cliente mande header. |
| 7 | **Eviction de buckets a 2 min de inactividad** | Sin eviction, `ConcurrentHashMap` crece monotonically con cada IP única → memory leak. Pasados 2 min un cliente seguramente vuelve con bucket lleno (tampoco castiga al que vuelve). |
| 8 | **HikariCP `maximum-pool-size=1`** | SQLite **no soporta escrituras concurrentes** (a lo sumo WAL las serializa). Pool de 1 evita SQLITE_BUSY. Es la elección correcta dado el storage; deja de serlo si migrás a Postgres. |
| 9 | **`Page<Product>` de Spring filtra al dominio en `GetProductStockUseCase`** | Es una "fuga" deliberada: replicar `Page` en dominio era código sin valor para esta prueba. Se documenta como deuda. |
| 10 | **Rank dispara desde `afterCommit` del listado** | Listar productos no debería revertirse si rank falla. Y rank no debería sumar latencia al GET. Decoupling temporal vía afterCommit + `@Async`. |
| 11 | **Excepciones de dominio propias bajo `DomainException`** | El `GlobalExceptionHandler` mapea por tipo, no por mensaje. El dominio nunca importa `HttpStatus`. |

---

# 3) Preguntas tipo defensa — y las respuestas correctas

**P1.** ¿Qué pasa si el proceso muere entre el `INSERT` del `ProductRequest` y el `afterCommit` callback? ¿Se procesa la request?

**P2.** Dos requests POST con el mismo `Idempotency-Key` llegan al mismo tiempo. ¿Qué garantiza que sólo una crea el producto?

**P3.** ¿Por qué `BaseApplicationService.execute()` es `final`?

**P4.** El `TokenBucket` usa `AtomicLong.compareAndSet`. ¿Es lock-free? ¿Tiene starvation?

**P5.** ¿Qué pasa con un cliente que cambia de IP cada request (NAT móvil)?

**P6.** En `RankProductService.recordProductView` hacés `findBySku` y luego `incrementWeight`. ¿Race condition? ¿Por qué no?

**P7.** Si el thread pool async se llena, ¿qué experimenta el cliente?

**P8.** ¿Qué impide que un atacante use idempotency keys distintos para saltarse rate limit?

### Correcciones / respuestas

**R1.** Trampa común: "se pierde". **Respuesta correcta:** la fila quedó en `PENDING` en DB, **pero el async nunca se disparó porque `afterCommit` se ejecuta en memoria del proceso**. Resultado: request huérfana en `PENDING` para siempre. **Esto es una debilidad real** — falta un *recovery job* (scheduled) que escanee `PENDING` con `created_at < now-X` y los re-encole.

**R2.** Dos capas defienden:
1. `productRequestRepository.findByIdempotencyKey()` — si una ya commiteó, la otra ve cache y devuelve la misma respuesta.
2. Si llegan tan juntas que ninguna ve a la otra, ambas intentan `tryAcquire` → la `UNIQUE` constraint en `idempotency_keys.key` deja pasar **una sola**; la otra recibe `DataIntegrityViolationException` → 422 `IdempotencyConflict`. **La unique constraint en DB es el árbitro real**, no el código Java.

**R3.** Para que las subclases **no puedan saltarse** el `validate() → process() → postProcess()`. Es la esencia del Template Method: la estructura es invariante, sólo los huecos son polimórficos. Si lo dejás abierto, alguien override `execute` y rompe la invariante de validación previa.

**R4.** Lock-free sí (CAS retry loop). **Starvation teórica sí**: bajo contención extrema un hilo puede perder el CAS infinitas veces. En la práctica con 100 tokens/seg y JVM moderna no es un problema. Mejorable con `LongAdder` o backoff, no necesario para esta escala.

**R5.** Cada IP nueva → bucket nuevo con cuota llena → **se saltea efectivamente el rate limit**. Mitigación correcta: forzar `X-Api-Key` (lo dice CLAUDE.md como default) y degradar IP a "best effort". El código actual es laxo a propósito porque el reto no lo exige; en producción no.

**R6.** Hay race teóricamente: dos hilos leen weight=5, ambos incrementan → final 6 en vez de 7. **Pero `incrementWeight` se implementa como `UPDATE products SET weight = weight + 1 WHERE id = ?`** (atómico en SQL), y el `findBySku` previo sólo se usa para obtener el `id`. El `findBySku` no participa en el cálculo del incremento, así que no hay lost update.

**R7.** `productTaskExecutor` con queue=100. Lleno → `TaskRejectedException` → `GlobalExceptionHandler` → **HTTP 503 con "Task queue is full"**. El cliente debe retry. Punto fino: como el dispatch es en `afterCommit`, si la tarea se rechaza ahí adentro, **la TX ya commiteó** → quedan requests `PENDING` sin worker. Otra razón para tener recovery job.

**R8.** Nada — los idempotency keys no se cuentan contra rate limit. Y no deberían: rate limit es por cliente, idempotency es por operación. La protección contra abuso es el rate limit por `X-Api-Key`/IP, no la idempotencia.

---

# 4) Debilidades, trade-offs y mejoras

### Debilidades reales del código actual
1. **Sin recovery de requests `PENDING` huérfanas.** Si el JVM muere entre commit y dispatch (R1) o si la queue rechaza, la fila queda colgada. Falta `@Scheduled` que escanee `status='PENDING' AND created_at < now-Xmin` y re-encole.
2. **Rate limit es in-memory por instancia.** Con dos réplicas detrás de un LB, cada una tiene su propio `ConcurrentHashMap` → cuota efectiva = 2× la nominal.
3. **Identificación por IP es defeatable** (NAT, IPv6 rotación). Aceptable como fallback, no como primario.
4. **`Page<Product>` de Spring se cuela al puerto `GetProductStockUseCase`**. Acoplamiento dominio→Spring que viola el principio que el resto del código respeta.
5. **`UpdateProductService` lee el `Product` para validar status pero el commit final lo hace el async worker** que vuelve a leerlo — la "validación" sync se basa en datos que pueden cambiar antes del worker. No es bug funcional (el worker re-lee), pero la validación sync es informativa, no enforzable.
6. **`HikariCP pool=1` serializa todo**: con N threads async y 100 req/s, esto **es** el cuello de botella. Bajo carga real saturás latencia, no throughput de cómputo.
7. **`PauseProductService` no usa lock de idempotencia**. Genera la idempotency key determinísticamente y no la inserta en `idempotency_keys` — dos pause concurrentes del mismo SKU podrían generar dos `ProductRequest` con la misma key → violación de UNIQUE → 500. Bug latente.
8. **No hay control de versiones optimista efectivo**: el campo `version` existe en `Product` pero el flujo de update no compara versions. El `@Version` de JPA debería estar usándolo, pero `reconstitute` re-construye con la version vieja sin validación.
9. **Métricas / observabilidad cero.** Sin Micrometer, sin trace IDs en logs, sin contadores de rate-limit hits.
10. **Validación duplicada**: `validate()` en cada service repite null-checks que Bean Validation ya hace en el DTO. Defensa-en-profundidad, pero centralizable.
11. **`incrementWeight` se dispara N veces por listado** (`forEach`) — un listado de 100 productos = 100 UPDATEs serializados (pool=1). Hot-spot.
12. **`GlobalExceptionHandler.handleGeneric(Exception)` esconde stacktraces** — bien para el cliente, pero sin logging interno perdés el debug.

### Trade-offs aceptados (no debilidades, decisiones explícitas)
- SQLite + pool=1 → simplicidad y portabilidad a costa de throughput.
- Async para Create/Update → mejor UX bajo carga, peor para clientes que esperan respuesta inmediata.
- Idempotencia en tabla SQL → consistente y simple; más lento que Redis.
- Rate limit local → cero infra extra; no escala horizontalmente sin cambios.

### Mejoras "con más tiempo" — priorizadas

**Top (alto valor, costo medio):**
1. **Recovery scheduler** para requests `PENDING` huérfanas. ~30 líneas, te salva de bug silencioso en producción.
2. **Logging estructurado + Micrometer**: contadores de rate-limit-rejects, request-state-transitions, queue-depth. MDC con `requestId`/`idempotencyKey`.
3. **Optimistic locking real**: usar `@Version` en JPA y propagar al dominio; rechazar updates con version stale → 409.
4. **Fix bug de `PauseProductService`**: meter el insert al `idempotency_keys` igual que Create/Update.

**Medio (escalabilidad):**
5. **Migrar rate limit a Bucket4j + Redis** (o Hazelcast) para clusterizar. Mantener el bucket local como L1 cache.
6. **Postgres + pool=10**: subir throughput 10×, aprovechar el async real.
7. **DLQ para requests `FAILED`**: que un humano/proceso pueda reprocesarlas.
8. **Outbox pattern formal**: hoy estás "casi" outbox (la tabla `product_requests` actúa como tal). Formalizarlo: un poller separado que dispatcha desde la tabla en vez de depender de `afterCommit`. Sobrevive a crashes.

**Bajo (calidad):**
9. **Tests de concurrencia** sobre `IdempotencyLockAdapter` y `TokenBucket` con `jcstress` o multi-threaded JUnit.
10. **Contract tests** entre controller y use cases (Pact o simple verificación de schema).
11. **Auth real**: JWT/OAuth en vez de `X-Api-Key` opaco.
12. **Sacar `Page<Spring>` del dominio** — usar `PageResult` propio en todo el flujo.
13. **Idempotency key en respuesta**: devolver el mismo header echoed, para clientes que lo logean.
14. **Circuit breaker** en el async worker si el repo empieza a fallar (Resilience4j).
