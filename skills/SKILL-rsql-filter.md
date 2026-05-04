# Skill: rsql-filter

## Cuándo usar este skill
Activá este skill cuando el brief pida soporte de filtrado dinámico
sobre un endpoint GET con parámetro `?filter=`.

---

## Qué es RSQL
RSQL es una sintaxis de filtro REST-friendly:
```
?filter=category==TECH;age>18
?filter=name==foo,name==bar     # coma = OR
?filter=status!=DELETED
```

## Dependencia requerida
```xml
<dependency>
    <groupId>io.github.perplexhub</groupId>
    <artifactId>rsql-querydsl-all</artifactId>
    <version>6.0.21</version>
</dependency>
```
O alternativamente `crnk-filtering` si ya está en el proyecto.

## Paso 1 — Aceptar el parámetro en el controller
```java
@GetMapping
public ResponseEntity<ApiResponse<Page<ResponseDto>>> findAll(
    @RequestParam(required = false, defaultValue = "") String filter,
    @RequestParam(defaultValue = "0")  int page,
    @RequestParam(defaultValue = "20") int size
) {
    var pageable = PageRequest.of(page, size);
    var command  = new FindAllCommand(filter, pageable);
    return ResponseEntity.ok(ApiResponse.ok(useCase.findAll(command)));
}
```

## Paso 2 — Definir el Command con el filtro crudo
```java
// domain/model/command/FindAllCommand.java
public record FindAllCommand(
    String rsqlFilter,     // string crudo — el servicio lo parsea
    Pageable pageable
) {}
```

## Paso 3 — Parsear RSQL en el service (NO en el controller)
El controller pasa el string crudo. El service lo convierte a `Specification<T>`:
```java
// application/service/FindAllService.java
@Override
protected Page<ResponseDto> process(FindAllCommand command) {
    Specification<SampleJpaEntity> spec = command.rsqlFilter().isBlank()
        ? Specification.where(null)
        : RSQLJPASupport.toSpecification(command.rsqlFilter());

    return dataRepository
        .findAll(spec, command.pageable())
        .map(ResponseDto::from);
}
```

## Paso 4 — Manejar errores de RSQL inválido
```java
// En GlobalExceptionHandler:
@ExceptionHandler(RSQLParserException.class)
public ResponseEntity<ApiResponse<Void>> handleRsql(RSQLParserException ex) {
    return ResponseEntity.badRequest()
        .body(ApiResponse.error("Invalid filter syntax: " + ex.getMessage()));
}
```

## Checklist
- [ ] El filtro RSQL llega como `String` al controller — no se parsea ahí
- [ ] El string vacío (`""`) se trata como "sin filtro" — devuelve todo
- [ ] Los errores de sintaxis RSQL devuelven 400 con mensaje descriptivo
- [ ] El test cubre: filtro válido, filtro inválido, sin filtro
