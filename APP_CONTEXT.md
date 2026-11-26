# ExerciseTrackerApp — Contexto del proyecto
_v0.1 · 2026-11-25 · Estado: aprobado_

## 1. Visión
App Android personal para crear rutinas de ejercicio a partir de ejercicios
consultados en una API pública (WorkoutX). Referencia de producto: Hevy.
Fase 1: buscar ejercicios y ver su detalle. Fase 2: crear rutinas.

## 2. Usuarios y casos de uso
Usuario único (el autor). Casos: buscar un ejercicio por nombre, consultar su
detalle y (fase 2) añadirlo a una rutina.

## 3. Alcance
### MVP (Must) — Fase 1
Búsqueda con cancelación, lista de resultados, detalle (≥3 campos), caché en
memoria por query con TTL de 5 minutos.
### Siguientes — Fase 2 (Should)
Crear, editar y borrar rutinas; añadir ejercicios a rutinas; persistencia con Room.
### Fuera de alcance (Won't, por ahora)
Registro de series/repeticiones/peso, cuentas de usuario, sincronización en la
nube, wearables, publicación en Play Store.

## 4. Features
| ID | Feature | Prioridad | Descripción | Criterios de aceptación |
|----|---------|-----------|-------------|-------------------------|
| F1 | Búsqueda | Must | Campo de texto en la primera pantalla; resultados en lista | Resultados de la API mostrados en lista |
| F2 | Cancelación | Must | Nueva búsqueda cancela la anterior | Nunca se muestran resultados de una búsqueda antigua |
| F3 | Detalle | Must | Navegar al tocar un elemento | ≥3 campos del ejercicio visibles |
| F4 | Caché por query | Must | En memoria, TTL 5 min | Con caché válida no hay llamada de red; si expira se recarga y se actualiza |
| F5 | Tests | Must | Domain con mocks; Data (uso y expiración de caché); presentación opcional | Tests pasan |
| F6 | README | Must | API elegida, ejecución, decisiones (caché, cancelación, arquitectura) | README entregado |
| F7 | Rutinas | Should | CRUD de rutinas con ejercicios, persistidas en Room | Pendiente de detallar en fase 2 |

## 5. Flujos y pantallas
Flujo principal: Búsqueda → Detalle.
- Búsqueda: estados inicial/vacío, cargando, resultados, sin resultados, error.
- Detalle: cargando, contenido, error.
(Pantallas de rutinas: fase 2.)

## 6. Datos y backend
- API: WorkoutX v1 (verificada en https://workoutxapp.com/docs.html, 2026-11-26). Base `https://api.workoutxapp.com/v1`. API key en la cabecera `X-WorkoutX-Key` (nunca en la URL).
  - Búsqueda: `GET /exercises/name/:name` (coincidencia parcial, sin paginación documentada). Devuelve array con `id, name, bodyPart, target, equipment`.
  - Detalle: `GET /exercises/exercise/:id?lang=en|de|es|fr|zh-SG|zh-HK`. Objeto con `id, name, bodyPart, target, equipment, secondaryMuscles, instructions[], gifUrl, category, difficulty, mechanic, force, description...`. 404 si no existe.
  - Plan Free: 500 peticiones en total (sin renovación), 30/min, máx. 10 resultados por petición. La búsqueda multifiltro (`/exercises/search`) da 403 en Free: no usar.
  - Errores: JSON con `error`, `message`, `status`. 401 clave ausente/inválida, 403 plan/cuenta, 404 no existe, 429 límite.
- Solo online en fase 1; caché en memoria por query.
- Entidades fase 1: Exercise. Fase 2: Routine, RoutineExercise (Room).
- Sin autenticación de usuario.

## 7. Requisitos no funcionales
minSdk 26. UI en español con strings externalizados. Kotlin + Jetpack Compose.
Capas Data / Domain / Presentation. Cancelación con coroutines estructuradas.
Accesibilidad básica (ver skill android-accessibility).
Seguridad: API key en local.properties (fuera de git) inyectada vía BuildConfig.

## 8. Integraciones y permisos
Permiso INTERNET. Sin otras integraciones.

## 9. Producto y negocio
Uso personal, sin monetización. Plazos y métricas: no definidos.

## 10. Restricciones técnicas conocidas
Stack: Kotlin + Jetpack Compose (ver skill android-architecture).

## 11. Riesgos y supuestos
- Riesgo: WorkoutX podría no ofrecer búsqueda por nombre. Validar primero.
- Riesgo: la clave de API es extraíble del APK (aceptable para uso personal).
- Riesgo: el plan Free tiene solo 500 peticiones en total sin renovación. Caché, debounce y mínimo de 2 caracteres son críticos; hay que mostrar un error específico en 429.
- Supuesto: el contenido por defecto está en inglés. El detalle admite `lang=es` según la documentación; falta comprobar si traduce todos los campos.

## 12. Preguntas abiertas / decisiones pendientes
1. ~~¿WorkoutX tiene búsqueda por nombre?~~ Confirmado por la lista de endpoints de su documentación (captura del usuario, 2026-11-26): existen "List exercises", "Get by ID" y "Search by name". Sin confirmar: rutas exactas, cabecera de la clave, límites de uso y formato de errores.
2. ~~¿Qué campos tiene un ejercicio para el detalle?~~ Resuelto (ver sección 6). Detalle por id con llamada propia, porque la búsqueda solo trae 5 campos.
3. ¿Hay plazo de entrega?

## 13. Glosario
Rutina: conjunto ordenado de ejercicios. Ejercicio: elemento individual de la API.
TTL: tiempo de validez de una entrada de caché (5 minutos).
