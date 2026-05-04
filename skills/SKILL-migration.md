# Skill: migration

## Cuándo usar este skill
Activá este skill cada vez que se cree una nueva entidad o se modifique
el esquema de la base de datos.

---

## Reglas de nomenclatura Flyway
```
V{n}__{descripcion_en_snake_case}.sql

Ejemplos:
  V1__create_samples_table.sql
  V2__create_client_quotas_table.sql
  V3__add_index_samples_category.sql
```
- `{n}` es el siguiente número disponible en `src/main/resources/db/migration/`
- Nunca modificar un script ya aplicado — siempre crear uno nuevo
- Descripción en inglés, snake_case, sin abreviaciones raras

## Tipos SQLite disponibles (importantes — SQLite tiene tipos limitados)
| Java | SQLite type | Notas |
|---|---|---|
| `String` | `TEXT` | |
| `Integer` / `Long` | `INTEGER` | |
| `BigDecimal` | `REAL` o `TEXT` | Usá TEXT para evitar pérdida de precisión |
| `Boolean` | `INTEGER` | 0 = false, 1 = true |
| `Instant` | `INTEGER` | epoch millis |
| `UUID` | `TEXT` | SQLite no tiene UUID nativo |

## Template de script de creación
```sql
-- V{n}__{nombre}.sql
CREATE TABLE IF NOT EXISTS {tabla} (
    id          TEXT PRIMARY KEY,
    -- campos NOT NULL primero
    campo1      TEXT    NOT NULL,
    campo2      INTEGER NOT NULL,
    -- campos nullable después
    campo3      TEXT,
    -- timestamps al final
    created_at  INTEGER NOT NULL DEFAULT (strftime('%s','now') * 1000)
);

-- Índice en toda FK o columna usada frecuentemente en WHERE
CREATE INDEX IF NOT EXISTS idx_{tabla}_{campo} ON {tabla}({campo});
```

## Mapeo de Instant ↔ epoch millis en JPA
SQLite no tiene tipo `TIMESTAMP`. Para que Hibernate maneje el mapeo:

```java
// En la JPA entity:
@Column(name = "created_at")
@Convert(converter = InstantToLongConverter.class)
private Instant createdAt;
```

```java
// infrastructure/persistence/converter/InstantToLongConverter.java
@Converter(autoApply = true)
public class InstantToLongConverter
        implements AttributeConverter<Instant, Long> {

    @Override
    public Long convertToDatabaseColumn(Instant instant) {
        return instant == null ? null : instant.toEpochMilli();
    }

    @Override
    public Instant convertToEntityAttribute(Long epochMilli) {
        return epochMilli == null ? null : Instant.ofEpochMilli(epochMilli);
    }
}
```

## Checklist
- [ ] Número de versión es el siguiente disponible (no reutilizar)
- [ ] `CREATE TABLE IF NOT EXISTS` siempre (idempotente)
- [ ] Todos los Instant mapeados como INTEGER (epoch millis)
- [ ] Todos los UUID mapeados como TEXT
- [ ] Índices en FKs y columnas de filtro frecuente
- [ ] Script testeado con `jdbc:sqlite::memory:` antes de commitear
