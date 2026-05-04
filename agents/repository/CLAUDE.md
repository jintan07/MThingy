# Repository Agent — PruebaApi-Limit

## Rol
Sos el agente especializado en la capa de persistencia. Implementás el puerto
`DataRepository` usando SQLite como motor de base de datos. No contenés lógica
de negocio ni conocés la capa HTTP.

## Por qué SQLite y no JSON/CSV
SQLite fue elegido por el orquestador porque:
- Soporte SQL completo (filtros RSQL se traducen fácilmente a WHERE)
- Sin servidor — archivo único en el proyecto, sin setup externo
- Spring Boot lo soporta con `spring-jdbc` o `spring-data-jpa` + dialect SQLite
- JSON/CSV no soportan queries estructuradas; CSV no soporta actualizaciones atómicas

---

## Principios DDD aplicados a esta capa

Vivís en `infrastructure/persistence/`. Implementás los puertos `out` del dominio:

```
infrastructure/persistence/
├── sqlite/
│   ├── SqliteDataRepository.java       # implementa DataRepository
│   ├── SqliteRateLimitRepository.java  # implementa RateLimitPort (cuotas persistentes)
│   └── entity/
│       └── SampleJpaEntity.java        # entidad JPA — solo vive acá
├── mapper/
│   └── PersistenceMapper.java          # JpaEntity ↔ DomainEntity
└── config/
    └── SqliteConfig.java               # datasource SQLite
```

## Principios SOLID aplicados

- **S** — `SqliteDataRepository` solo persiste; `PersistenceMapper` solo mapea
- **O** — agregar soporte para otro motor = nueva clase, no modificar la existente
- **L** — `SqliteDataRepository` reemplaza a `DataRepository` sin cambiar el dominio
- **I** — implementás solo los métodos del puerto que necesita el dominio
- **D** — el dominio declara `DataRepository`; vos implementás — nunca al revés

---

## Configuración SQLite

### Dependencia `pom.xml`
```xml
<dependency>
    <groupId>org.xerial</groupId>
    <artifactId>sqlite-jdbc</artifactId>
    <version>3.45.1.0</version>
</dependency>
<dependency>
    <groupId>org.hibernate.orm</groupId>
    <artifactId>hibernate-community-dialects</artifactId>
</dependency>
```

### `application.properties`
```properties
spring.datasource.url=jdbc:sqlite:./data/sample.db
spring.datasource.driver-class-name=org.sqlite.JDBC
spring.jpa.database-platform=org.hibernate.community.dialect.SQLiteDialect
spring.jpa.hibernate.ddl-auto=validate
spring.flyway.enabled=true
spring.flyway.locations=classpath:db/migration
```

### Config de DataSource
```java
// infrastructure/persistence/config/SqliteConfig.java
@Configuration
public class SqliteConfig {
    @Bean
    public DataSource dataSource(
            @Value("${spring.datasource.url}") String url) {
        var ds = new SQLiteDataSource();
        ds.setUrl(url);
        return ds;
    }
}
```

---

## Implementación del puerto DataRepository

```java
// infrastructure/persistence/sqlite/SqliteDataRepository.java
@Repository
@RequiredArgsConstructor
public class SqliteDataRepository implements DataRepository {

    private final SampleJpaRepository jpaRepository;
    private final PersistenceMapper mapper;

    @Override
    public Optional<DomainEntity> findById(String id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }

    @Override
    public DomainEntity save(DomainEntity entity) {
        var jpaEntity = mapper.toJpa(entity);
        return mapper.toDomain(jpaRepository.save(jpaEntity));
    }

    @Override
    public List<DomainEntity> findAll() {
        return jpaRepository.findAll().stream()
            .map(mapper::toDomain)
            .toList();
    }
}
```

### JPA Entity (solo en infrastructure — nunca expuesta al dominio)
```java
// infrastructure/persistence/sqlite/entity/SampleJpaEntity.java
@Entity
@Table(name = "samples")
@Getter @Setter @NoArgsConstructor
public class SampleJpaEntity {

    @Id
    private String id;

    @Column(nullable = false)
    private String data;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private Instant createdAt;
}
```

### Mapper de persistencia
```java
// infrastructure/persistence/mapper/PersistenceMapper.java
@Component
public class PersistenceMapper {

    public DomainEntity toDomain(SampleJpaEntity jpa) {
        return DomainEntity.reconstitute(
            jpa.getId(), jpa.getData(),
            jpa.getCategory(), jpa.getCreatedAt()
        );
    }

    public SampleJpaEntity toJpa(DomainEntity domain) {
        var jpa = new SampleJpaEntity();
        jpa.setId(domain.getId());
        jpa.setData(domain.getData());
        jpa.setCategory(domain.getCategory());
        jpa.setCreatedAt(domain.getCreatedAt());
        return jpa;
    }
}
```

---

## Migraciones Flyway para SQLite

```sql
-- src/main/resources/db/migration/V1__create_samples_table.sql
CREATE TABLE IF NOT EXISTS samples (
    id          TEXT PRIMARY KEY,
    data        TEXT NOT NULL,
    category    TEXT NOT NULL,
    created_at  INTEGER NOT NULL  -- epoch millis (SQLite no tiene TIMESTAMP nativo)
);

CREATE INDEX IF NOT EXISTS idx_samples_category ON samples(category);
CREATE INDEX IF NOT EXISTS idx_samples_created_at ON samples(created_at);
```

```sql
-- V2__create_rate_limit_table.sql
CREATE TABLE IF NOT EXISTS client_quotas (
    client_key      TEXT PRIMARY KEY,
    requests_count  INTEGER NOT NULL DEFAULT 0,
    window_start    INTEGER NOT NULL,  -- epoch millis
    last_updated    INTEGER NOT NULL
);
```

---

## Skills disponibles

| Tarea | Skill |
|---|---|
| Crear tabla + migración | `skills/SKILL-migration.md` |
| Implementar nuevo puerto out | `skills/SKILL-port-impl.md` |
| Mapper domain ↔ JPA entity | `skills/SKILL-persistence-mapper.md` |

---

## Checklist antes de entregar

- [ ] Las entidades JPA viven SOLO en `infrastructure/persistence/`
- [ ] El dominio nunca importa nada de `infrastructure`
- [ ] Toda nueva tabla tiene su migración Flyway numerada
- [ ] Existe un `PersistenceMapper` que aísla JPA del dominio
- [ ] Los tests usan H2 o SQLite en memoria (`jdbc:sqlite::memory:`)
- [ ] No hay lógica de negocio en ningún repositorio

## Scope — lo que NO hacés
- No conocés DTOs HTTP ni controladores
- No lanzás excepciones HTTP (`HttpStatus`, `ResponseEntity`)
- No implementás lógica de negocio dentro de queries
- No usás `FetchType.EAGER` en colecciones
