# Skill: create-testcase

## Cuándo usar este skill
Activá este skill cada vez que necesités agregar un nuevo archivo de testcase
o cuando el orquestador te delegue validar un nuevo flujo.

---

## Paso 1 — Nombrar el archivo

Convención: `test_{NNN}_{descripcion_corta}.json`

Donde `{NNN}` es el siguiente número disponible en el directorio. Verificá
siempre cuántos archivos `.json` existen antes de crear uno nuevo.

## Paso 2 — Agregar la línea en `description.txt`

ANTES de crear el JSON, agregá la línea en `description.txt`:

```
test_NNN_{descripcion}.json: {Descripción legible del test}
```

El número de líneas en `description.txt` DEBE ser igual al número de archivos `.json`.

## Paso 3 — Estructura del JSON (NDJSON — una línea por request)

Cada línea es un objeto JSON independiente. No hay arrays ni separadores.

Template POST:
```json
{"request":{"method":"POST","url":"/api/v1/samples","headers":{"Content-Type":"application/json"},"body":{"data":"VALOR","category":"AB","limit":5}},"response":{"status_code":"201"}}
```

Template GET sin validar body:
```json
{"request":{"method":"GET","url":"/api/v1/samples","headers":{"Content-Type":"application/json"},"body":{}},"response":{"status_code":"200"}}
```

Template GET validando body como array JSON:
```json
{"request":{"method":"GET","url":"/api/v1/samples","headers":{"Content-Type":"application/json"},"body":{}},"response":{"status_code":"200","headers":{"Content-Type":"application/json"},"body":[{"data":"VALOR","category":"AB"}]}}
```

Template PUT:
```json
{"request":{"method":"PUT","url":"/api/v1/samples/{id}","headers":{"Content-Type":"application/json"},"body":{"data":"NUEVO"}},"response":{"status_code":"200"}}
```

Template DELETE:
```json
{"request":{"method":"DELETE","url":"/api/v1/samples/{id}","headers":{"Content-Type":"application/json"},"body":{}},"response":{"status_code":"204"}}
```

## Paso 4 — Reglas de validación del body

Solo se valida body en GET con status 200 y Content-Type en headers de response.

- `Content-Type: application/json` → compara como array JSON (tamaño + cada elemento por índice con equals())
- `Content-Type: text/plain` → comparación exacta de string
- Sin `headers` en response → solo valida status code

## Paso 5 — Flujos secuenciales

Para testear POST + GET en secuencia, usá dos líneas en el mismo archivo:

```
linea 1: POST → 201
linea 2: GET  → 200 con body que incluye el recurso creado
```

El test falla en la primera línea que no cumple y no continúa con las siguientes.

## Checklist antes de guardar
- [ ] Cada línea es un JSON válido completo (no multiline)
- [ ] status_code es siempre string ("201", no 201)
- [ ] description.txt tiene la nueva línea agregada
- [ ] Cantidad de líneas en description.txt == cantidad de archivos .json
- [ ] Si validás body, el JSON del body en response es un array [...]
