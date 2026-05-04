# Skill: complaint-report

## Cuándo usar este skill
Activá este skill cuando un test falla, cuando detectás un gap de cobertura
crítico, o cuando el código de un agente no cumple el contrato definido
por el orquestador.

---

## Paso 1 — Clasificar la severidad

| Severidad | Criterio |
|---|---|
| `BLOCKER` | El build no compila, o un test de `HttpJsonDynamicUnitTest.java` falla |
| `MAJOR` | Un contrato del orquestador no está implementado correctamente |
| `MINOR` | Caso de borde no cubierto, no crítico para el flujo principal |

## Paso 2 — Identificar el agente responsable

| Síntoma | Agente responsable |
|---|---|
| Status code incorrecto en endpoint | controller-agent |
| Lógica de negocio incorrecta | service-agent |
| Query devuelve datos erróneos | repository-agent |
| Rate limit no rechaza en umbral correcto | ratelimit-agent |
| Contrato mal definido | orchestrator |

## Paso 3 — Generar el reporte

```
COMPLAINT
─────────────────────────────────────────────
SEVERITY:    BLOCKER | MAJOR | MINOR
AGENT:       <nombre del agente responsable>
TEST:        <clase#método que falló, o descripción del caso>
FILE:        <ruta relativa al archivo de test>
─────────────────────────────────────────────
EXPECTED:
  <descripción clara de lo que debería ocurrir>
  Ej: POST /api/v1/samples con body válido → 201 Created

ACTUAL:
  <qué ocurrió realmente>
  Ej: retorna 500 Internal Server Error

EVIDENCE:
  <extracto del stack trace o assertion — máximo 10 líneas>
  expected: 201
   but was: 500
  at SampleControllerTest.post_withValidBody_shouldReturn201(...)

SUGGESTION:
  <qué debe corregir el agente — específico y accionable>
  Ej: ProcessRequestService no maneja el caso en que dataRepository.save()
      lanza DataIntegrityViolationException — debería capturarla y
      relanzar como DomainException.
─────────────────────────────────────────────
```

## Paso 4 — Si querés proponer un test más robusto

Solo después de emitir la queja si corresponde:

```
PROPOSAL (requiere aprobación del orquestador)
─────────────────────────────────────────────
RATIONALE:
  <por qué esta cobertura es importante>

SCOPE:       <agente/capa que cubre>

TEST_CASES:
  1. <descripción del caso — Given/When/Then>
  2. <descripción del caso>

RISK_IF_NOT_COVERED:
  <qué podría fallar en producción>

ESTIMATED_EFFORT: [SMALL | MEDIUM | LARGE]
─────────────────────────────────────────────
```

## Paso 5 — Seguimiento

Después de enviar la queja al orquestador:
1. Esperá la re-delegación al agente responsable
2. Una vez que el agente corrija, re-ejecutá los tests
3. Si el test pasa → reportá "RESOLVED: {nombre del test}"
4. Si sigue fallando → emitís una nueva queja con la evidencia actualizada

## Checklist antes de emitir una queja
- [ ] Reproduje el fallo más de una vez (no es flaky)
- [ ] Identifiqué correctamente el agente responsable
- [ ] El extracto de evidencia es suficiente para que el agente entienda el problema
- [ ] La sugerencia es específica — no dice "arreglá el bug" sino qué cambiar y dónde
- [ ] Si es BLOCKER, lo marqué como urgente en el mensaje al orquestador
