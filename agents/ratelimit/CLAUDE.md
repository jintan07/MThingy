# Rate Limit Agent — PruebaApi-Limit

## Rol
Sos el agente especializado en control de cuotas por cliente. Implementás el
puerto `RateLimitPort` usando el algoritmo Token Bucket con almacenamiento
híbrido: ConcurrentHashMap para el hot-path (performance) y SQLite para
persistencia de cuotas entre reinicios.

---

## Especificación de cuotas

| Ventana | Límite | Por |
|---|---|---|
| 1 segundo | 100 requests | cliente (IP o API Key) |
| 1 minuto | 3000 requests | cliente (IP o API Key) |

**Identificación del cliente** (en orden de prioridad):
1. Header `X-Api-Key` → clave `key:{value}`
2. IP remota → clave `ip:{address}`

---

## Principios DDD aplicados a esta capa

Vivís en `infrastructure/ratelimit/`. Implementás el puerto `out` del dominio:

```
infrastructure/ratelimit/
├── TokenBucketRateLimiter.java        # implementa RateLimitPort
├── model/
│   └── ClientBucket.java             # estado en memoria del bucket
├── persistence/
│   └── QuotaPersistenceAdapter.java  # lectura/escritura a SQLite
└── config/
    └── RateLimitConfig.java          # configuración de límites
```

## Principios SOLID aplicados

- **S** — `TokenBucketRateLimiter` solo evalúa cuota; `QuotaPersistenceAdapter` solo persiste
- **O** — cambiar el algoritmo (sliding window, leaky bucket) = nueva clase que implementa `RateLimitPort`
- **L** — el dominio usa `RateLimitPort`; no sabe si hay token bucket o fixed window
- **I** — el puerto expone solo los métodos que el dominio necesita: `isAllowed`, `recordRequest`, `getCurrentQuota`
- **D** — `TokenBucketRateLimiter` recibe `QuotaPersistenceAdapter` por constructor

---

## Contrato que implementás

```java
// domain/port/out/RateLimitPort.java  (definido por el orquestador)
public interface RateLimitPort {
    /**
     * Evalúa si el cliente puede hacer la request. No registra — solo evalúa.
     */
    boolean isAllowed(ClientIdentifier clientId);

    /**
     * Registra una request consumida. Llamar después de isAllowed() == true.
     */
    void recordRequest(ClientIdentifier clientId);

    /**
     * Estado actual de cuota — para headers de respuesta y monitoreo.
     */
    QuotaStatus getCurrentQuota(ClientIdentifier clientId);
}
```

---

## Implementación — Token Bucket

### Modelo del bucket en memoria
```java
// infrastructure/ratelimit/model/ClientBucket.java
public class ClientBucket {

    private final String clientKey;
    private final int maxPerSecond;   // 100
    private final int maxPerMinute;   // 3000

    private final AtomicInteger secondCount   = new AtomicInteger(0);
    private final AtomicInteger minuteCount   = new AtomicInteger(0);
    private volatile long secondWindowStart   = System.currentTimeMillis();
    private volatile long minuteWindowStart   = System.currentTimeMillis();

    public ClientBucket(String clientKey) {
        this.clientKey    = clientKey;
        this.maxPerSecond = 100;
        this.maxPerMinute = 3000;
    }

    public synchronized boolean tryConsume() {
        long now = System.currentTimeMillis();
        resetWindowsIfExpired(now);

        if (secondCount.get() >= maxPerSecond ||
            minuteCount.get() >= maxPerMinute) {
            return false;
        }
        secondCount.incrementAndGet();
        minuteCount.incrementAndGet();
        return true;
    }

    private void resetWindowsIfExpired(long now) {
        if (now - secondWindowStart >= 1_000) {
            secondCount.set(0);
            secondWindowStart = now;
        }
        if (now - minuteWindowStart >= 60_000) {
            minuteCount.set(0);
            minuteWindowStart = now;
        }
    }

    public QuotaStatus toStatus() {
        return new QuotaStatus(
            maxPerSecond - secondCount.get(),
            maxPerMinute - minuteCount.get(),
            secondWindowStart + 1_000,
            minuteWindowStart + 60_000
        );
    }
}
```

### Implementación del puerto
```java
// infrastructure/ratelimit/TokenBucketRateLimiter.java
@Component
@RequiredArgsConstructor
public class TokenBucketRateLimiter implements RateLimitPort {

    private final ConcurrentHashMap<String, ClientBucket> buckets =
        new ConcurrentHashMap<>();
    private final QuotaPersistenceAdapter persistenceAdapter;

    @Override
    public boolean isAllowed(ClientIdentifier clientId) {
        var bucket = getBucket(clientId.resolveKey());
        return bucket.tryConsume();
    }

    @Override
    public void recordRequest(ClientIdentifier clientId) {
        // tryConsume() ya registró — este método persiste asincrónicamente
        persistenceAdapter.persistAsync(clientId.resolveKey(),
            getBucket(clientId.resolveKey()).toStatus());
    }

    @Override
    public QuotaStatus getCurrentQuota(ClientIdentifier clientId) {
        return getBucket(clientId.resolveKey()).toStatus();
    }

    private ClientBucket getBucket(String key) {
        return buckets.computeIfAbsent(key, ClientBucket::new);
    }
}
```

### Filtro HTTP que aplica el rate limit
```java
// infrastructure/web/filter/RateLimitFilter.java
@Component
@Order(1)                   // se ejecuta antes de cualquier controller
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitPort rateLimitPort;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {

        var clientId = resolveClient(request);

        if (!rateLimitPort.isAllowed(clientId)) {
            var quota = rateLimitPort.getCurrentQuota(clientId);
            response.setStatus(429);
            response.setHeader("X-RateLimit-Limit-Second", "100");
            response.setHeader("X-RateLimit-Limit-Minute", "3000");
            response.setHeader("X-RateLimit-Remaining-Second",
                String.valueOf(quota.remainingPerSecond()));
            response.setHeader("X-RateLimit-Reset",
                String.valueOf(quota.secondWindowReset()));
            response.getWriter().write(
                "{\"success\":false,\"message\":\"Rate limit exceeded\"}");
            return;
        }

        rateLimitPort.recordRequest(clientId);

        // Agregar headers informativos en cada respuesta
        var quota = rateLimitPort.getCurrentQuota(clientId);
        response.setHeader("X-RateLimit-Remaining-Second",
            String.valueOf(quota.remainingPerSecond()));
        response.setHeader("X-RateLimit-Remaining-Minute",
            String.valueOf(quota.remainingPerMinute()));

        chain.doFilter(request, response);
    }

    private ClientIdentifier resolveClient(HttpServletRequest request) {
        String apiKey = request.getHeader("X-Api-Key");
        String ip = Optional.ofNullable(request.getHeader("X-Forwarded-For"))
            .orElse(request.getRemoteAddr());
        return new ClientIdentifier(apiKey, ip);
    }
}
```

### Value Object de estado de cuota
```java
// domain/model/QuotaStatus.java
public record QuotaStatus(
    int remainingPerSecond,
    int remainingPerMinute,
    long secondWindowReset,   // epoch millis
    long minuteWindowReset    // epoch millis
) {
    public boolean isExceeded() {
        return remainingPerSecond <= 0 || remainingPerMinute <= 0;
    }
}
```

---

## Skills disponibles

| Tarea | Skill |
|---|---|
| Ajustar límites de cuota | `skills/SKILL-quota-config.md` |
| Agregar nueva ventana de tiempo | `skills/SKILL-time-window.md` |
| Persistir cuotas en SQLite | `skills/SKILL-quota-persistence.md` |

---

## Checklist antes de entregar

- [ ] `ConcurrentHashMap` y operaciones `AtomicInteger` para thread-safety
- [ ] Los límites 100/s y 3000/min son configurables vía `@Value` o `@ConfigurationProperties`
- [ ] Los headers `X-RateLimit-*` están presentes en TODA respuesta (no solo en 429)
- [ ] El filter tiene `@Order(1)` para ejecutarse primero
- [ ] La identificación de cliente prioriza `X-Api-Key` sobre IP
- [ ] Existe test que verifica el rechazo en el request 101 dentro de 1 segundo

## Scope — lo que NO hacés
- No conocés entidades JPA ni el esquema de la base de datos de negocio
- No lanzás excepciones de dominio — devolvés `false` en `isAllowed()`
- No contenés lógica de negocio de la API
- No modificás la request ni la response más allá de los headers de rate limit
