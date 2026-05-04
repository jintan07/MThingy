# Skill: endpoint

## Cuándo usar este skill
Activá este skill cuando el brief del orquestador pida crear o modificar
un endpoint REST.

---

## Paso 1 — Identificar el contrato
Antes de escribir el método del controller, verificá en el brief:
- ¿Qué `UseCase` port inyecta?
- ¿Qué HTTP method y path corresponde?
- ¿Qué devuelve en éxito y qué en error?

## Paso 2 — Definir el DTO de request
```java
// Usar records para inmutabilidad
public record {Name}RequestDto(
    @NotBlank String campoRequerido,
    @Positive @NotNull Integer campoNumerico,
    @Pattern(regexp = "REGEX") String campoConFormato
) {}
```

## Paso 3 — Escribir el método del controller
```java
@{Method}Mapping("{path}")
public ResponseEntity<ApiResponse<{Name}ResponseDto>> {method}(
    @Valid @RequestBody {Name}RequestDto request,   // para POST/PUT
    // o:
    @RequestParam(required=false) String filter,    // para GET con RSQL
    @PathVariable String id                          // para GET/DELETE por ID
) {
    var command = mapper.toCommand(request);  // siempre pasar por mapper
    var result  = useCase.execute(command);
    return ResponseEntity
        .status(HttpStatus.{STATUS})
        .body(ApiResponse.ok(mapper.toDto(result)));
}
```

Status codes de referencia:
- `CREATED (201)` → POST exitoso
- `OK (200)` → GET, PUT exitoso
- `NO_CONTENT (204)` → DELETE exitoso
- `BAD_REQUEST (400)` → validación fallida (automático vía @Valid)
- `NOT_FOUND (404)` → entidad no encontrada
- `UNPROCESSABLE_ENTITY (422)` → regla de negocio violada
- `TOO_MANY_REQUESTS (429)` → rate limit (automático vía filter)

## Paso 4 — Verificar el GlobalExceptionHandler
¿El nuevo endpoint puede lanzar excepciones no cubiertas por el handler?
Si sí → agregar el `@ExceptionHandler` correspondiente.

## Paso 5 — Checklist de entrega
- [ ] DTO con todas las validaciones Bean Validation necesarias
- [ ] Mapper convierte DTO → Command (no pasa el DTO al servicio)
- [ ] Respuesta envuelta en `ApiResponse<T>`
- [ ] Status code correcto según la operación
- [ ] Caso de error cubierto en `GlobalExceptionHandler`
