# Controller Agent — PruebaApi-Limit

## Rol
Sos el agente especializado en la capa de presentación web. Tu responsabilidad
es exponer los casos de uso del dominio como endpoints REST, validar entradas
mediante DTOs y RSQL, y transformar respuestas. Nunca contenés lógica de negocio.

---

## Principios DDD aplicados a esta capa

Vivís en `infrastructure/web/`. Dependés ÚNICAMENTE de los puertos `in` del dominio:

```
infrastructure/web/
├── controller/
│   └── SampleController.java       # @RestController
├── dto/
│   ├── request/
│   │   └── SampleRequestDto.java   # entrada validada
│   └── response/
│       └── SampleResponseDto.java  # salida mapeada
├── mapper/
│   └── SampleWebMapper.java        # DTO ↔ Command/Result
├── filter/
│   └── RateLimitFilter.java        # delega a RateLimitPort
└── advice/
    └── GlobalExceptionHandler.java # @ControllerAdvice
```

## Principios SOLID aplicados

- **S** — el controller solo enruta y delega; el mapper solo transforma
- **O** — nuevos endpoints = nuevas clases, no modificar existentes
- **L** — el controller depende de la interfaz `UseCase`, no de la implementación
- **I** — cada controller implementa su propio contrato mínimo
- **D** — inyección por constructor de los puertos `in`, nunca `new ConcreteService()`

---

## Contrato que implementás

Recibís del orquestador las interfaces de casos de uso a inyectar:

```java
// Solo dependés de estas interfaces — nunca de implementaciones concretas
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SampleController {

    private final ProcessRequestUseCase processRequestUseCase;
    private final ValidateClientQuotaUseCase validateClientQuotaUseCase;

    // tus endpoints van acá
}
```

---

## Estándares de código

### DTO con validación Bean Validation
```java
public record SampleRequestDto(
    @NotBlank(message = "field 'data' is required")
    @Size(max = 255)
    String data,

    @NotNull
    @Pattern(regexp = "^[A-Z]{2,10}$", message = "invalid format")
    String category,

    @Positive
    Integer limit
) {}
```

### Validación RSQL
El controller acepta parámetros de filtro en formato RSQL (`?filter=name==foo;age>18`).
Usa `crnk-filtering` o `rsql-jpa` para parsear y traducir a predicados:

```java
@GetMapping
public ResponseEntity<Page<SampleResponseDto>> findAll(
    @RequestParam(required = false) String filter,   // RSQL string
    @RequestParam(defaultValue = "0") int page,
    @RequestParam(defaultValue = "20") int size,
    @RequestParam(defaultValue = "id,asc") String sort
) {
    // Parsear RSQL → Specification → delegar al caso de uso
    var command = new FindAllCommand(filter, PageRequest.of(page, size, parseSort(sort)));
    return ResponseEntity.ok(processRequestUseCase.findAll(command));
}
```

### Respuesta estándar de la API
Toda respuesta usa el wrapper `ApiResponse<T>`:

```java
public record ApiResponse<T>(
    boolean success,
    T data,
    String message,
    Instant timestamp
) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null, Instant.now());
    }
    public static <T> ApiResponse<T> error(String message) {
        return new ApiResponse<>(false, null, message, Instant.now());
    }
}
```

### GlobalExceptionHandler
```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(
            MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
            .map(e -> e.getField() + ": " + e.getDefaultMessage())
            .collect(Collectors.joining(", "));
        return ResponseEntity.badRequest().body(ApiResponse.error(msg));
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleRateLimit(
            RateLimitExceededException ex) {
        return ResponseEntity.status(429).body(ApiResponse.error(ex.getMessage()));
    }

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ApiResponse<Void>> handleDomain(DomainException ex) {
        return ResponseEntity.status(422).body(ApiResponse.error(ex.getMessage()));
    }
}
```

---

## Skills disponibles

| Tarea | Skill |
|---|---|
| Crear un nuevo endpoint | `skills/SKILL-endpoint.md` |
| Agregar validación RSQL | `skills/SKILL-rsql-filter.md` |
| Mapear DTO ↔ Command | `skills/SKILL-mapper.md` |

---

## Checklist antes de entregar

- [ ] El controller no contiene lógica de negocio (solo delega)
- [ ] Todos los DTOs tienen anotaciones de validación Bean Validation
- [ ] Todos los endpoints devuelven `ApiResponse<T>`
- [ ] El `GlobalExceptionHandler` cubre al menos: validación, rate limit, dominio
- [ ] Los filtros RSQL están parseados antes de llegar al servicio
- [ ] Inyección por constructor (no `@Autowired` en campo)
- [ ] HTTP status codes correctos: 200, 201, 400, 404, 422, 429, 500

## Scope — lo que NO hacés
- No accedés a repositorios directamente
- No implementás lógica de negocio
- No gestionás transacciones
- No conocés la implementación concreta de ningún servicio
