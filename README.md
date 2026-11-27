# ExerciseTrackerApp

App Android personal para consultar ejercicios de una API pública (WorkoutX) y, en una fase posterior, montar rutinas de entrenamiento. Referencia de producto: Hevy.

## Descripción y alcance

**Fase 1 (esta entrega):**
- Búsqueda de ejercicios por nombre, con cancelación de la búsqueda anterior.
- Lista de resultados.
- Pantalla de detalle (zona, músculo principal, equipamiento, músculos secundarios, dificultad, mecánica, fuerza, descripción e instrucciones).
- Caché en memoria con TTL de 5 minutos.
- Accesibilidad básica (descripciones de contenido, encabezados, regiones en vivo, áreas táctiles de al menos 48 dp, escalado de fuente).

**Fase 2 (pendiente):** crear, editar y borrar rutinas, añadir ejercicios a rutinas y persistirlas con Room.

**Fuera de alcance:** registro de series/repeticiones/peso, cuentas de usuario, sincronización en la nube, wearables y publicación en Play Store.

## API elegida: WorkoutX v1

- Documentación: https://workoutxapp.com/docs.html
- Base: `https://api.workoutxapp.com/v1`
- Autenticación: cabecera `X-WorkoutX-Key` (nunca en la URL).
- Endpoints usados:
  - `GET /exercises/name/:name`: búsqueda por nombre (coincidencia parcial). Devuelve `id, name, bodyPart, target, equipment`.
  - `GET /exercises/exercise/:id`: detalle de un ejercicio. Devuelve además `secondaryMuscles, instructions, difficulty, mechanic, force, description, gifUrl...`. Responde 404 si no existe.
- Plan Free: **500 peticiones en total, sin renovación**, 30 por minuto y máximo 10 resultados por petición.
- No se usa `/exercises/search` (búsqueda multifiltro): devuelve 403 en el plan Free.

## Cómo ejecutar

Requisitos: JDK 17, Android Studio reciente (o SDK de Android instalado). `compileSdk` 36, `targetSdk` 36, `minSdk` 26.

1. Copia `local.properties.example` a `local.properties` (ignorado por git).
2. Rellena `WORKOUTX_API_KEY=` con tu clave de WorkoutX (se inyecta en `BuildConfig`). Android Studio añade `sdk.dir` automáticamente; si compilas por consola, defínelo tú.
3. Compila y prueba:

```
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Sin clave, el build funciona pero las llamadas a la API devolverán 401 (la app muestra un error específico).

## Decisiones de diseño

### Caché
- En memoria (se pierde al cerrar el proceso), dentro del repositorio singleton.
- Clave: query normalizada para búsquedas e `id` para detalles.
- TTL de 5 minutos: con entrada válida no hay llamada de red; si expira se recarga y se actualiza.
- Solo se cachean éxitos; los errores nunca se guardan.
- Motivo: el plan Free solo da 500 peticiones en total, por lo que cada petición evitada cuenta.

### Cancelación y control de peticiones
- `flatMapLatest` en los ViewModels: una nueva petición cancela la anterior, así que nunca se muestran resultados antiguos.
- Debounce de 400 ms al escribir y mínimo de 2 caracteres para buscar.
- Cooldown de 5 s para el botón Reintentar tras errores 429 o de servidor, y de 1,5 s tras el resto de errores reintentables (red, tiempo agotado, desconocido), para no gastar cuota. Reintentar se ignora mientras hay una carga en curso.
- Un error 429 no se reintenta automáticamente.
- Las excepciones de cancelación se relanzan siempre (concurrencia estructurada, sin `GlobalScope`).

### Arquitectura
- Módulos Gradle: `domain` (modelos, repositorio como interfaz, casos de uso; JVM puro), `data` (Retrofit + kotlinx.serialization, caché, mapeo de errores) y `app` (UI, ViewModels, Hilt).
- MVVM con flujo de datos unidireccional: la UI es una función de un estado inmutable (`SearchUiState`, `DetailUiState`) y emite eventos hacia el ViewModel.
- Inyección con Hilt.
- `SavedStateHandle`: guarda el texto de búsqueda (sobrevive a la muerte del proceso) y recibe el `exerciseId` del detalle.
- Navigation Compose con rutas de texto: `search` y `detail/{exerciseId}` (el id se codifica en la URL).

## Errores y límite de peticiones (429)

Los fallos de red/HTTP se traducen a errores de dominio y, en la UI, a mensajes específicos: sin conexión, tiempo agotado, clave inválida o ausente (401), sin acceso (403), no encontrado (404, solo detalle), límite de peticiones (429), error de servidor (5xx) y desconocido. El botón Reintentar solo aparece cuando reintentar puede servir (no en 401, 403 ni 404).

## Limitaciones

- El contenido de los ejercicios está en inglés; las etiquetas de la UI están en español. No se usa `lang=es` porque no se ha comprobado que traduzca todos los campos.
- No se muestra `gifUrl` (sin carga de imágenes en esta fase).
- La clave de API se puede extraer del APK; es aceptable para uso personal, no para distribución.
- Solo funciona online; no hay persistencia en disco.
- El plan Free limita el total a 500 peticiones sin renovación.

## Estructura

```
app/      UI (Compose), ViewModels, navegación, DI (Hilt)
data/     API remota, caché con TTL, implementación del repositorio
domain/   modelos, interfaz del repositorio, casos de uso
```

## Fase 2

Rutinas (entidades `Routine` y `RoutineExercise`), persistencia con Room, y pantallas para crear, editar y borrar rutinas y añadirles ejercicios.
