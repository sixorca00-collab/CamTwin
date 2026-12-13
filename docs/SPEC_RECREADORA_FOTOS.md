# CamTwin — Especificación Técnica: Recreadora de Fotos por Siluetas — Android Standalone (100 % Local y Sin IA)

## 1. Visión General y Restricciones del Proyecto

* **Plataforma:** Exclusivamente **Android** (API 26+ / Android 8.0 en adelante), compilada como un APK autónomo para instalarse directamente en el teléfono.

* **Funcionamiento 100 % Autónomo (Offline / Sin PC / Sin Wi-Fi):**

  * La aplicación debe ejecutarse de forma totalmente independiente en el dispositivo móvil, sin requerir conexión a Internet, Wi-Fi, datos móviles, servidores externos ni conexión USB/ADB a una PC durante su uso.

  * Todas las librerías nativas (incluido OpenCV) deben ir empaquetadas dentro del propio APK (`jniLibs` / módulo local) para que no dependan de gestores externos en el teléfono.

  * Prohibido incluir el permiso `android.permission.INTERNET` en el `AndroidManifest.xml`.

* **Restricción Estricta (Zero-AI):**

  * **Sin Inteligencia Artificial:** Prohibido el uso de redes neuronales, modelos preentrenados (ML Kit, MediaPipe, TensorFlow Lite, ONNX, YOLO, etc.) o inferencia de *machine learning*. Toda la detección y comparación debe basarse exclusivamente en visión por computadora clásica (procesamiento de píxeles, morfología matemática, contornos y momentos geométricos dentro de regiones delimitadas).

* **Almacenamiento en Memoria Volátil (RAM) y Exportación Controlada:**

  * Las fotografías capturadas se almacenan exclusivamente en memoria RAM durante la sesión activa.

  * El usuario decide explícitamente si **Descargar** (guardar en el almacenamiento local del dispositivo) o **Descartar** (liberar de RAM) cada fotografía.

## 2. Stack Tecnológico Definitivo (Para Repositorio GitHub)

* **Lenguaje:** Kotlin 2.x

* **Interfaz de Usuario (UI):** Jetpack Compose (Material 3) + `Canvas` nativo para renderizar recuadros de selección (*Select Area*) y guías de siluetas en tiempo real.

* **Cámara:** AndroidX CameraX (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`):

  * `ImageAnalysis` configurado con `STRATEGY_KEEP_ONLY_LATEST` en resolución baja (`320x240` o `480x360`) ejecutándose en un `ExecutorService` dedicado.

  * `ImageCapture` en máxima resolución del sensor al disparar el temporizador.

* **Visión por Computadora Clásica:** OpenCV Android SDK (empaquetado localmente como módulo `:opencv` en el proyecto Gradle, usando únicamente `Imgproc` y `Core`). El módulo `dnn` no se usa y se excluye del empaquetado para reducir el tamaño del APK; OpenCV no añade dependencias de red.

* **Asincronía y Estado:** Kotlin Coroutines y `StateFlow`.

* **Sistema de Construcción:** Gradle (Kotlin DSL `.kts`) configurado para generar un APK autónomo (`assembleDebug` / `assembleRelease`).

## 3. Estructura del Repositorio en GitHub

```
CamTwin/
├── app/
│   ├── src/main/
│   │   ├── AndroidManifest.xml          # CAMERA, VIBRATE y WRITE_EXTERNAL_STORAGE (maxSdk 28); sin INTERNET
│   │   ├── java/com/personal/camtwin/
│   │   │   ├── MainActivity.kt          # Punto de entrada y gestión de permisos
│   │   │   ├── vision/
│   │   │   │   ├── RoiModel.kt              # Modelo de recuadros (Select Area) por sujeto
│   │   │   │   ├── SilhouetteExtractor.kt   # Extracción y limpieza de contornos dentro de cada ROI
│   │   │   │   └── PoseComparator.kt        # Normalización 64x64, IoU y puntuación >= 80 %
│   │   │   ├── capture/
│   │   │   │   ├── CountdownStateMachine.kt # Máquina de estados con umbral 80 % y gracia
│   │   │   │   └── RamPhotoRepository.kt    # Galería en RAM (solo recreadas) y descarga local
│   │   │   └── ui/
│   │   │       ├── ReferenceSetupScreen.kt  # Carga de foto, dibujo de ROIs (Select Area) y umbral
│   │   │       ├── CameraOverlayScreen.kt   # Visor CameraX + siluetas guía + temporizador
│   │   │       └── RecreatedGalleryScreen.kt # Galería exclusiva de fotos recreadas (Descargar/Descartar)
│   │   └── res/
├── opencv/                              # Módulo local de OpenCV Android (sin dependencias de red)
├── docs/
│   └── SPEC_RECREADORA_FOTOS.md         # Este documento
├── .gitignore
└── README.md                            # Instrucciones de compilación e instalación de APK

```

## 4. Particularidades de Entorno Android

1. **Gestión de Cámaras (Frontal vs. Trasera) y Espejo:**

   * Alternancia instantánea entre `CameraSelector.DEFAULT_BACK_CAMERA` y `CameraSelector.DEFAULT_FRONT_CAMERA`.

   * En cámara frontal, aplicar transformación espejo horizontal (`scaleX = -1f`) tanto en el `Canvas` de las siluetas guía/ROIs como en el `Mat` analizado para que la alineación sea natural.

2. **Rotación del Sensor y EXIF:**

   * Usar `imageProxy.imageInfo.rotationDegrees` en `ImageAnalysis` para rotar el `Mat` de OpenCV antes de recortar cada ROI y extraer contornos, garantizando que funcione correctamente en vertical (*Portrait*) y horizontal (*Landscape*).

   * Leer metadatos EXIF al cargar la imagen de referencia desde el selector nativo del sistema (`ActivityResultContracts.PickVisualMedia`).

3. **Permisos Mínimos:**

   * Solicitar en tiempo de ejecución `android.permission.CAMERA`.

   * En Android 8 y 9 (API 26–28), declarar y solicitar `WRITE_EXTERNAL_STORAGE` con `android:maxSdkVersion="28"`, necesario para guardar en la galería; desde API 29 `MediaStore` no lo requiere.

   * `android.permission.VIBRATE` para el feedback háptico (permiso normal, se concede al instalar).

   * Usar el *Photo Picker* nativo de Android (`PickVisualMedia`) para leer la imagen de referencia sin necesidad de permisos amplios de almacenamiento, y `MediaStore` en Android 10+ (API 29+) para descargar las fotos recreadas aprobadas por el usuario.

4. **Feedback Háptico y Sonoro Local:**

   * Uso de `Vibrator` / `VibratorManager` para vibraciones cortas en cada segundo del temporizador y vibración doble al capturar.

   * Uso de `ToneGenerator` nativo de Android (sin archivos de audio externos) para emitir pitidos de cuenta regresiva **solo con la cámara trasera**, porque quien posa no ve la pantalla; con la frontal la propia pantalla es la referencia visual y no suenan.

## 5. Flujo Funcional de la Aplicación

1. **Carga de Imagen de Referencia y Selección de Áreas (*Select Area*):**

   * El usuario selecciona una imagen local del teléfono.

   * Sobre la imagen de referencia, el usuario dibuja uno o varios recuadros táctiles (*ROIs*: `ROI_1`, `ROI_2`, ..., `ROI_N`) alrededor de cada persona cuya silueta quiere recrear.

   * **Ventaja clave:** Al limitar el análisis exclusivamente al interior de cada recuadro, se ignoran maniquíes, transeúntes, muebles u objetos del fondo, y se resuelve de forma determinista el manejo de múltiples personas ($N$ recuadros = $N$ siluetas independientes).

2. **Extracción y Ajuste de Siluetas por Recuadro:**

   * `SilhouetteExtractor` procesa cada `ROI` de forma independiente para obtener la silueta dominante dentro de ese rectángulo.

   * *Sliders* táctiles para ajustar sensibilidad de contraste/bordes y suavizado morfológico hasta ver limpia cada silueta dentro de su cuadro.

3. **Vista de Cámara en Tiempo Real con Guías:**

   * Visor CameraX a pantalla completa mostrando los recuadros objetivo y las siluetas guía superpuestas como contornos semitransparentes (Rojo: `< 80 %`, Amarillo: estabilizando en `>= 80 %`, Verde: conteo activo).

   * Indicador visual en pantalla del porcentaje de similitud actual (ej. `84 %`) por cada silueta.

   * Botón opcional **"Capturar Fondo Vacío"** (ideal con trípode) para aplicar sustracción de fondo dentro de cada ROI.

4. **Temporizador con Umbral Mínimo del 80 % y Margen de Tolerancia:**

   * Para iniciar o mantener la cuenta regresiva (`3s`, `5s` o `10s`), **todas** las siluetas seleccionadas deben alcanzar al menos un **80 % de similitud** (`score >= 0.80`).

   * **Margen de error / suavizado (anti-frustración):** Como sostener el teléfono o mantener la pose perfecta en móvil tiene micro-movimientos, el motor aplica un promedio móvil de los últimos 3 cuadros y un margen de gracia de `250 ms` antes de cancelar si el puntaje baja momentáneamente del `80 %`. Si cae por debajo del margen de tolerancia o supera los `250 ms` fuera de pose, el temporizador se reinicia automáticamente desde el inicio para garantizar una similitud real en la foto final.

   * Al llegar a `0`, se dispara `ImageCapture` en memoria (`OnImageCapturedCallback`) sin escribir en disco.

5. **Revisión Post-Captura (Descargar o Descartar) y Galería de Recreadas:**

   * Inmediatamente tras la captura (o desde el acceso rápido de sesión), el usuario puede **Descargar** la foto (se guarda en la galería del teléfono en una carpeta dedicada, ej. `Pictures/Recreadas`) o **Descartar** (se elimina de la RAM al instante).

   * **Galería Exclusiva de Fotos Recreación (*Only Recreated*):** Pantalla dedicada que muestra **únicamente** las fotografías recreadas durante la sesión actual (nunca mezcla las fotos de referencia usadas como guía), permitiendo revisarlas, descargarlas en lote o limpiar la sesión.

## 6. Arquitectura de Visión por Computadora Clásica (OpenCV)

### 6.1. Pipeline de Extracción de Silueta dentro de cada ROI (*Select Area*)

Para cada recuadro `ROI_i` (definido en coordenadas normalizadas $[0.0, 1.0]$ respecto al encuadre para adaptarse a cualquier resolución de pantalla o sensor):

1. **Recorte de Región de Interés:** Extraer submatriz `subMat` correspondiente a `ROI_i` sobre el frame reducido (`ancho base = 320px`).

2. **Escala de Grises y Suavizado:**

   * `Imgproc.cvtColor(subMat, gray, Imgproc.COLOR_RGBA2GRAY)`

   * `Imgproc.GaussianBlur(gray, blurred, Size(5.0, 5.0), 0.0)`

3. **Binarización:**

   * **Por Contraste / Otsu:** `Imgproc.threshold(blurred, binary, thresh, 255.0, Imgproc.THRESH_BINARY_INV)` (o `THRESH_OTSU`).

   * **Por Sustracción de Fondo (si hay** $I_{\text{fondo}}$**):** `Core.absdiff(blurred, bgGrayRoi, diff)` seguido de `Imgproc.threshold(diff, binary, thresh, 255.0, Imgproc.THRESH_BINARY)`.

4. **Limpieza Morfológica:**

   * `Imgproc.morphologyEx(binary, clean, Imgproc.MORPH_CLOSE, kernel)` para cerrar huecos internos en ropa o cuerpo.

5. **Selección de Contorno Dominante del ROI:**

   * `Imgproc.findContours(clean, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)`

   * Seleccionar el contorno de mayor área dentro de `ROI_i`, siempre que supere el `10 %` del área del propio recuadro (descartando ruido menor).

### 6.2. Comparación Geométrica por Recuadro (Umbral $\ge 80\%$)

Para cada par de siluetas $(C_{\text{ref}, i}, C_{\text{cam}, i})$ dentro de `ROI_i`:

1. **Normalización:** Recortar cada máscara binaria a su `Rect` (*Bounding Box*) interno y redimensionar a `64x64` (`Imgproc.resize(..., Size(64.0, 64.0), interpolation = INTER_NEAREST)`).

2. **Cálculo de IoU (Intersection over Union):**

   * `Core.bitwise_and(maskRef64, maskCam64, intersection)`

   * `Core.bitwise_or(maskRef64, maskCam64, union)`

   * $\text{IoU}_i = \frac{\text{Core.countNonZero(intersection)}}{\text{Core.countNonZero(union)}}$

3. **Verificación de Proporción y Posición dentro del ROI:**

   * Similitud de relación de aspecto ($r = w / h$): $S_{\text{aspecto}, i} = 1 - \min\left(1, \frac{\vert{}r_{\text{ref}} - r_{\text{cam}}\vert{}}{r_{\text{ref}}}\right)$

   * Similitud de posición del centroide relativo dentro del ROI: $S_{\text{posición}, i} = \max(0, 1 - 2 \cdot d_{\text{norm}})$

   * **Medición de `d_norm`:** distancia euclidiana entre el centroide detectado `(x_c, y_c)` y el de referencia `(x_ref, y_ref)`, dividida entre la diagonal del ROI ($\sqrt{w_{\text{roi}}^2 + h_{\text{roi}}^2}$). Ambos en el mismo espacio de coordenadas, después de aplicar rotación y espejo. Un desplazamiento mayor al 50 % de la diagonal anula la puntuación de posición.

4. **Puntuación Compuesta:**
   

   $$
   S_i = 0.65 \cdot \text{IoU}_i + 0.20 \cdot S_{\text{aspecto}, i} + 0.15 \cdot S_{\text{posición}, i}
   $$

   * **Regla de Aprobación (ventana deslizante de 3 fotogramas):**

     * Cada fotograma genera un `score` individual en `[0.0, 1.0]`, pero el umbral `>= 0.80` se evalúa sobre el **promedio aritmético de los últimos 3 fotogramas**, guardados en un búfer circular por ROI.

     * Tras iniciar la detección o tras un reinicio, si el búfer tiene 1 o 2 muestras se promedian las disponibles, exigiendo al menos 2 cuadros consecutivos para iniciar el temporizador.

     * Si el promedio cae por debajo de `0.80`, se abre una ventana de gracia de `250 ms`: si se recupera `>= 0.80` dentro de ella, el conteo sigue. Si pasan los `250 ms` o el promedio cae por debajo de `0.75`, el temporizador vuelve a su valor inicial y se limpia el conteo activo.

     * Con varios ROIs, cada uno mantiene su propio promedio y **todos** deben cumplir `promedio >= 0.80` a la vez para que el temporizador avance.

   * **Margen de Tolerancia:** Se calcula el promedio móvil de los últimos 3 frames ($S_{\text{suavizado}, i}$) y se otorga una ventana de gracia de `250 ms` (con piso de histéresis en $0.75$) antes de reiniciar el temporizador, evitando reinicios frustrantes por temblor de mano sin sacrificar la exigencia mínima del $80\%$.

## 7. Gestión de Memoria RAM y Galería de Recreación

* `RamPhotoRepository` mantiene en RAM una lista exclusiva de fotos recreadas (`MutableList<RecreatedPhoto>`), nunca mezclada con las imágenes de referencia.

* **Sin límite fijo de fotos** en sesión (cada una guarda el `ByteArray` JPEG 95 % + miniatura `240px`). Como la RAM es finita, antes de cada captura se comprueba la memoria disponible del proceso; si no alcanza para otra foto, se avisa al usuario para que descargue o descarte antes de seguir, en lugar de cerrar la app con pérdida de todas las fotos.

* Cada objeto `RecreatedPhoto` almacena:

  * `id`: Identificador único de captura.

  * `jpegBytes`: Imagen capturada en alta resolución en RAM.

  * `thumbnail`: `Bitmap` reducido para vista previa rápida.

  * `matchScore`: Porcentaje de similitud final logrado (ej. `85 %`).

  * `timestamp`: Hora de captura.

* **Acciones del usuario:**

  * **Descargar:** Escribe `jpegBytes` en `MediaStore.Images.Media` bajo el álbum `Recreadas` y marca la foto como guardada.

  * **Descartar:** Elimina la entrada de la lista, invoca `thumbnail.recycle()` y libera la RAM de inmediato.

  * **Cierre de app (`onDestroy`):** Libera automáticamente toda la memoria RAM de sesión.
