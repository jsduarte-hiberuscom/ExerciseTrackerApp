# ExerciseTrackerApp

App Android personal para consultar ejercicios del dataset público Free Exercise DB (sin clave de API) y, en una fase posterior, montar rutinas de entrenamiento. Referencia de producto: Hevy.

## Descripción y alcance

**Fase 1 (esta entrega):**
- Búsqueda de ejercicios por nombre, con cancelación de la búsqueda anterior.
- Lista de resultados.
- Pantalla de detalle (categoría, músculos principales y secundarios, equipamiento, nivel, mecánica, fuerza e instrucciones).
- Caché en memoria con TTL de 5 minutos.
- Accesibilidad básica (descripciones de contenido, encabezados, regiones en vivo, áreas táctiles de al menos 48 dp, escalado de fuente).

**Fase 2 (pendiente):** crear, editar y borrar rutinas, añadir ejercicios a rutinas y persistirlas con Room.

**Fuera de alcance:** registro de series/repeticiones/peso, cuentas de usuario, sincronización en la nube, wearables y publicación en Play Store.

## Fuente de datos: Free Exercise DB

- Repositorio: https://github.com/yuhonas/free-exercise-db (licencia Unlicense, dominio público).
- No es una API REST sino un **dataset estático** servido desde GitHub, sin clave ni cuenta:
  `GET https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/dist/exercises.json`
- Es un array JSON de unos 870 ejercicios (~1 MB) con `id, name, category, level, force, mechanic, equipment, primaryMuscles, secondaryMuscles, instructions, images`. `force`, `mechanic` y `equipment` pueden ser `null`.
- No hay endpoint de búsqueda ni de detalle: el catálogo se descarga una vez y la búsqueda y el detalle se resuelven en local.
- Correspondencia con el modelo de dominio: `category` → `bodyPart` (se muestra como «Categoría»), `primaryMuscles` → `target`, `level` → `difficulty`. El dataset no tiene descripción ni GIF.
- Historial: la app se construyó primero sobre WorkoutX (plan Free de 500 peticiones y clave de API) y se migró a este dataset para eliminar la clave y la cuota.

## Cómo ejecutar

Requisitos: JDK 17, Android Studio reciente (o SDK de Android instalado). `compileSdk` 36, `targetSdk` 36, `minSdk` 26.

No hace falta ninguna clave de API. Android Studio añade `sdk.dir` a `local.properties` (ignorado por git) automáticamente; si compilas por consola, defínelo tú (hay un ejemplo en `local.properties.example`).

```
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

La primera búsqueda descarga el catálogo (~1 MB), así que necesita conexión.

## Decisiones de diseño

### Caché
- En memoria (se pierde al cerrar el proceso), dentro del repositorio singleton.
- Se cachea el **catálogo completo**, no cada query: búsqueda y detalle se resuelven en local sobre él.
- TTL de 5 minutos: con el catálogo válido no hay llamada de red; si expira, la siguiente búsqueda o detalle lo recarga y lo actualiza.
- Las peticiones concurrentes comparten una única descarga (un `Mutex`; las demás esperan y leen la caché).
- Solo se cachean éxitos; los errores nunca se guardan.
- Búsqueda local: todas las palabras de la query deben aparecer en el nombre (sin distinguir mayúsculas ni signos, así «sit up» encuentra «Sit-Up»); los nombres que empiezan por la query salen primero.

### Cancelación y control de peticiones
- `flatMapLatest` en los ViewModels: una nueva petición cancela la anterior, así que nunca se muestran resultados antiguos.
- Debounce de 400 ms al escribir y mínimo de 2 caracteres para buscar.
- Cooldown de 5 s para el botón Reintentar tras errores 429 o de servidor, y de 1,5 s tras el resto de errores reintentables (red, tiempo agotado, desconocido), para no machacar el servidor. Reintentar se ignora mientras hay una carga en curso.
- Un error 429 no se reintenta automáticamente.
- Las excepciones de cancelación se relanzan siempre (concurrencia estructurada, sin `GlobalScope`).

### Arquitectura
- Módulos Gradle: `domain` (modelos, repositorio como interfaz, casos de uso; JVM puro), `data` (Retrofit + kotlinx.serialization, catálogo en memoria con caché, búsqueda local, mapeo de errores) y `app` (UI, ViewModels, Hilt).
- MVVM con flujo de datos unidireccional: la UI es una función de un estado inmutable (`SearchUiState`, `DetailUiState`) y emite eventos hacia el ViewModel.
- Inyección con Hilt.
- `SavedStateHandle`: guarda el texto de búsqueda (sobrevive a la muerte del proceso) y recibe el `exerciseId` del detalle.
- Navigation Compose con rutas de texto: `search` y `detail/{exerciseId}` (el id se codifica en la URL).

## Errores y límite de peticiones (429)

Los fallos de red/HTTP al descargar el catálogo se traducen a errores de dominio y, en la UI, a mensajes específicos: sin conexión, tiempo agotado, sin acceso (401/403), no encontrado (404; en el detalle, también cuando el id no está en el catálogo), límite de descargas (429), error de servidor (5xx) y desconocido. El botón Reintentar solo aparece cuando reintentar puede servir (no en 401, 403 ni 404).

## Limitaciones

- El contenido de los ejercicios (nombres, instrucciones, músculos) está en inglés; las etiquetas de la UI están en español. El dataset no ofrece traducciones.
- No se muestran imágenes (el dataset las incluye en `images`, pero no hay carga de imágenes en esta fase).
- El dataset no tiene descripción ni zona corporal; «Categoría» (strength, stretching...) ocupa el lugar de la zona.
- Solo funciona online (descarga ~1 MB en la primera búsqueda); no hay persistencia en disco.
- La disponibilidad depende de GitHub (`raw.githubusercontent.com`) y de que el repositorio mantenga la ruta `dist/exercises.json`.

## Estructura

```
app/      UI (Compose), ViewModels, navegación, DI (Hilt)
data/     API remota, caché con TTL, implementación del repositorio
domain/   modelos, interfaz del repositorio, casos de uso
```

## Fase 2

Rutinas (entidades `Routine` y `RoutineExercise`), persistencia con Room, y pantallas para crear, editar y borrar rutinas y añadirles ejercicios.
