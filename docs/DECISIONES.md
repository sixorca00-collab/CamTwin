# Decisiones

Registro breve de decisiones de diseño. Una entrada por decisión.

## 2026-12-12 — Visión clásica con OpenCV en lugar de ML

- **Decisión:** comparar siluetas con IoU + relación de aspecto + posición del centroide sobre máscaras binarias obtenidas con OpenCV.
- **Descartado:** ML Kit, MediaPipe, TensorFlow Lite, ONNX, YOLO.
- **Motivo:** la restricción del producto es sin IA y offline. El enfoque clásico es determinista, se puede depurar paso a paso, corre rápido a 320 px y no añade modelos pesados al APK.

## 2026-12-12 — ROIs para aislar sujetos

- **Decisión:** el usuario dibuja un recuadro por persona y el análisis se limita a su interior.
- **Descartado:** detectar personas en todo el encuadre.
- **Motivo:** sin un detector de personas no hay forma fiable de distinguir a alguien de un maniquí o un mueble. Con recuadros, el fondo ajeno se ignora y N recuadros son N siluetas independientes, sin ambigüedad.

## 2026-12-12 — Sin límite fijo de fotos en RAM

- **Decisión:** no hay tope de fotos por sesión; antes de cada captura se comprueba la memoria libre del proceso y, si no alcanza, se avisa al usuario para que descargue o descarte.
- **Descartado:** un límite fijo (por ejemplo, 10 fotos).
- **Motivo:** la memoria disponible varía mucho entre teléfonos; un número fijo sobra en unos y se queda corto en otros. Lo que importa es no perder las fotos por un cierre por falta de memoria.

## 2026-12-12 — WRITE_EXTERNAL_STORAGE solo en API 26–28

- **Decisión:** declarar `WRITE_EXTERNAL_STORAGE` con `android:maxSdkVersion="28"`.
- **Descartado:** pedirlo en todas las versiones, o usar permisos amplios de almacenamiento.
- **Motivo:** en Android 8 y 9 hace falta para escribir en la galería; desde API 29 `MediaStore` no lo requiere. La foto de referencia se lee con el Photo Picker, que no necesita permisos.

## 2026-12-12 — OpenCV sin módulo dnn

- **Decisión:** usar solo `Core` e `Imgproc`; el módulo `dnn` se excluye del APK.
- **Descartado:** empaquetar el SDK de OpenCV completo.
- **Motivo:** `dnn` es justo la parte de inferencia que no queremos, y quitarlo reduce el tamaño del APK.

## 2026-12-12 — Umbral 0.80 con promedio de 3 frames, gracia de 250 ms y piso 0.75

- **Decisión:** cada ROI promedia los últimos 3 scores; todos deben estar en `>= 0.80` para que avance el temporizador. Si uno baja, hay 250 ms de gracia; si se agota o el promedio cae bajo 0.75, el temporizador se reinicia.
- **Descartado:** evaluar frame a frame sin suavizado; umbral más bajo.
- **Motivo:** con el móvil en la mano hay temblor constante. Sin suavizado ni gracia el conteo se reinicia a cada rato y frustra. El 80 % mantiene la exigencia para que la foto final se parezca de verdad.

## 2026-12-12 — Pitidos solo con cámara trasera

- **Decisión:** los pitidos de cuenta regresiva (`ToneGenerator`) suenan solo con la cámara trasera. La vibración se mantiene siempre.
- **Descartado:** pitidos con ambas cámaras.
- **Motivo:** con la trasera, quien posa no ve la pantalla y necesita una señal audible. Con la frontal la propia pantalla ya da la referencia.

## 2026-12-12 — Nombre y paquete

- **Decisión:** la app se llama CamTwin y el paquete es `com.personal.camtwin`.
