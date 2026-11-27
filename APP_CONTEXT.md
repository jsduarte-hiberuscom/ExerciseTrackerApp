# ExerciseTrackerApp — Contexto del proyecto
_v0.2 · 2026-11-27 · Estado: aprobado · v0.2: migración de WorkoutX a Free Exercise DB_

## 1. Visión
App Android personal para crear rutinas de ejercicio a partir de ejercicios
del dataset público Free Exercise DB (sin clave). Referencia de producto: Hevy.
Fase 1: buscar ejercicios y ver su detalle. Fase 2: crear rutinas.

## 2. Usuarios y casos de uso
Usuario único (el autor). Casos: buscar un ejercicio por nombre, consultar su
detalle y (fase 2) añadirlo a una rutina.

## 3. Alcance
### MVP (Must) — Fase 1
Búsqueda con cancelación, lista de resultados, detalle (≥3 campos), caché en
memoria con TTL de 5 minutos.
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
| F4 | Caché | Must | En memoria, TTL 5 min (se cachea el catálogo completo; la búsqueda es local) | Con caché válida no hay llamada de red; si expira se recarga y se actualiza |
| F5 | Tests | Must | Domain con mocks; Data (uso y expiración de caché); presentación opcional | Tests pasan |
| F6 | README | Must | API elegida, ejecución, decisiones (caché, cancelación, arquitectura) | README entregado |
| F7 | Rutinas | Should | CRUD de rutinas con ejercicios, persistidas en Room | Pendiente de detallar en fase 2 |

## 5. Flujos y pantallas
Flujo principal: Búsqueda → Detalle.
- Búsqueda: estados inicial/vacío, cargando, resultados, sin resultados, error.
- Detalle: cargando, contenido, error.
(Pantallas de rutinas: fase 2.)

## 6. Datos y backend
- Fuente: Free Exercise DB (https://github.com/yuhonas/free-exercise-db, Unlicense). Dataset estático, sin clave ni cuenta. Verificado con el fichero real el 2026-11-27: 876 ejercicios, todos parsean.
  - Catálogo: `GET https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/dist/exercises.json` (~1 MB). Array con `id, name, category, level, force, mechanic, equipment, primaryMuscles[], secondaryMuscles[], instructions[], images[]`. `force`, `mechanic` y `equipment` pueden ser `null`.
  - No hay endpoint de búsqueda ni de detalle: se descarga el catálogo una vez y búsqueda y detalle se resuelven en local.
  - No hay descripción, zona corporal ni GIF. Correspondencia: `category` → `bodyPart` («Categoría»), `primaryMuscles` → `target`, `level` → `difficulty`.
  - Sin cuota ni límite de peticiones propio; errores posibles de GitHub: 404 (ruta movida), 429, 5xx.
- Historial: la v0.1 usaba WorkoutX v1 (clave de API, plan Free de 500 peticiones en total). Se migró para no depender de una clave de API ni de una cuota limitada.
- Solo online en fase 1; caché en memoria del catálogo completo.
- Entidades fase 1: Exercise. Fase 2: Routine, RoutineExercise (Room).
- Sin autenticación de usuario.

## 7. Requisitos no funcionales
minSdk 26. UI en español con strings externalizados. Kotlin + Jetpack Compose.
Capas Data / Domain / Presentation. Cancelación con coroutines estructuradas.
Accesibilidad básica (ver skill android-accessibility).
Seguridad: la app no usa ninguna clave ni secreto; solo HTTPS (cleartext desactivado).

## 8. Integraciones y permisos
Permiso INTERNET. Sin otras integraciones.

## 9. Producto y negocio
Uso personal, sin monetización. Plazos y métricas: no definidos.

## 10. Restricciones técnicas conocidas
Stack: Kotlin + Jetpack Compose (ver skill android-architecture).

## 11. Riesgos y supuestos
- Riesgo: la app depende de GitHub (`raw.githubusercontent.com`) y de que el repositorio mantenga la ruta `dist/exercises.json`. Mitigación posible: empaquetar una copia del JSON en assets como respaldo.
- Riesgo: el catálogo pesa ~1 MB; en redes lentas la primera búsqueda tarda (timeout de llamada de 30 s).
- Supuesto: el contenido está solo en inglés; el dataset no ofrece traducciones.

## 12. Preguntas abiertas / decisiones pendientes
1. ~~¿Qué fuente de datos usar?~~ Resuelto: Free Exercise DB (sección 6). WorkoutX se descartó tras comprobar que su documentación no coincidía con las respuestas reales (la búsqueda venía envuelta en `{"total","count","data"}`).
2. ~~¿Qué campos tiene un ejercicio para el detalle?~~ Resuelto (ver sección 6). El detalle sale del mismo catálogo, sin llamada propia.
3. ¿Hay plazo de entrega?

## 13. Glosario
Rutina: conjunto ordenado de ejercicios. Ejercicio: elemento individual de la API.
TTL: tiempo de validez de una entrada de caché (5 minutos).
