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

- **Decisión:** el código usa solo `core`, `imgproc` e `imgcodecs`; las clases Java de `dnn` no se incluyen, así que no se puede invocar desde la app. El código nativo de `dnn` sigue dentro de `libopencv_java4.so` (ver "dnn excluido solo a nivel Java").
- **Descartado:** empaquetar el SDK de OpenCV completo.
- **Motivo:** `dnn` es justo la parte de inferencia que no queremos.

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

## 2026-12-12 — dnn excluido solo a nivel Java

- **Decisión:** se quitan las clases Java de `dnn`, pero se mantiene el `libopencv_java4.so` oficial tal cual.
- **Descartado:** recompilar OpenCV sin `dnn`.
- **Motivo:** la librería nativa es monolítica; separarla exige recompilar OpenCV entero. Se revisará si el tamaño del APK llega a molestar.

## 2026-12-12 — libc++_shared.so incluido en el módulo

- **Decisión:** `libc++_shared.so` del NDK r27c, el mismo con el que se compiló OpenCV 4.14, va dentro del módulo `opencv`.
- **Descartado:** obtenerlo del NDK con CMake en cada compilación.
- **Motivo:** así compilar no requiere tener NDK ni CMake instalados.

## 2026-12-12 — Niveles de SDK

- **Decisión:** `compileSdk` 37.1, `targetSdk` 35, `minSdk` 26.
- **Descartado:** un `compileSdk` más bajo.
- **Motivo:** las versiones actuales de las librerías androidx exigen compilar contra 37.1; el `targetSdk` se queda en 35 para no adoptar todavía cambios de comportamiento de versiones más nuevas.

## 2026-12-12 — ACCESS_NETWORK_STATE eliminado del manifiesto

- **Decisión:** `ACCESS_NETWORK_STATE`, que entra con media3 a través de CameraX 1.7, se elimina con `tools:node="remove"`, igual que `INTERNET`.
- **Descartado:** aceptar el permiso heredado.
- **Motivo:** la app es offline y el manifiesto final no debe declarar ningún permiso de red.

## 2026-12-12 — Binarios en git sin LFS

- **Decisión:** los `.so` (24 MB como máximo cada uno) se versionan en git normal.
- **Descartado:** Git LFS.
- **Motivo:** están por debajo del límite de GitHub y LFS añade cuotas y complejidad.

## 2026-12-12 — Solo ABIs arm64-v8a y armeabi-v7a

- **Decisión:** se empaquetan solo `arm64-v8a` y `armeabi-v7a`.
- **Descartado:** incluir `x86` y `x86_64`.
- **Motivo:** la app está pensada para teléfonos reales, que son ARM; las ABIs x86 solo servirían para emuladores y engordan el APK.

## 2026-12-14 — IoU calculado en Kotlin

- **Decisión:** el IoU se calcula recorriendo en Kotlin las dos máscaras de 64x64 como `ByteArray`.
- **Descartado:** `Core.bitwise_and` / `bitwise_or` / `countNonZero` como en la spec.
- **Motivo:** da el mismo resultado, se prueba en la JVM sin cargar OpenCV y la silueta de referencia no necesita un `Mat` vivo durante toda la sesión.

## 2026-12-14 — Máscara comparada: contorno dominante relleno

- **Decisión:** la máscara que se normaliza a 64x64 es el contorno dominante dibujado relleno, no la imagen binaria completa.
- **Descartado:** recortar la binaria tal cual.
- **Motivo:** la binaria arrastra ruido y manchas del fondo dentro del recuadro; el contorno relleno es solo la persona.

## 2026-12-14 — El tiempo en gracia no cuenta

- **Decisión:** mientras dura la gracia de 250 ms el temporizador no avanza; al recuperar la pose sigue desde donde estaba.
- **Descartado:** seguir descontando durante la gracia.
- **Motivo:** si no, la foto podría dispararse justo mientras el sujeto está fuera de pose.

## 2026-12-14 — FIRED hasta reset()

- **Decisión:** tras el disparo la máquina se queda en `FIRED` e ignora cuadros hasta que se llama a `reset()`.
- **Descartado:** rearmar sola al disparar.
- **Motivo:** con la pose mantenida volvería a contar y dispararía fotos en ráfaga.

## 2026-12-14 — Porcentaje truncado hacia abajo

- **Decisión:** el porcentaje que se muestra por recuadro se trunca, no se redondea.
- **Descartado:** redondear.
- **Motivo:** con 0.796 se vería 80 % en rojo; truncado se ve 79 % y cuadra con el color.

## 2026-12-18 — Polaridad automática del umbral

- **Decisión:** si más del 50 % del borde del ROI sale como primer plano tras umbralizar, se invierte la binaria.
- **Descartado:** un botón manual para invertir.
- **Motivo:** el usuario prefirió que funcione solo con sujetos claros sobre fondo oscuro, sin un control más.

## 2026-12-18 — Mapeo de los sliders

- **Decisión:** sensibilidad en el centro = Otsu; fuera del centro, umbral manual lineal 0–255. Suavizado = kernel de cierre de 1 a 9 px.
- **Descartado:** exponer el umbral y el kernel en crudo.
- **Motivo:** el centro da un buen valor por defecto sin tocar nada. Valores provisionales hasta probar en dispositivo.

## 2026-12-18 — Visor con la proporción de la referencia

- **Decisión:** el visor de cámara toma la proporción de la foto de referencia.
- **Descartado:** visor a pantalla completa.
- **Motivo:** los ROIs están normalizados a la foto; con otra proporción se deformarían y no caerían donde se dibujaron.

## 2026-12-18 — Un frame fallido no cierra la app

- **Decisión:** si OpenCV lanza en un frame, se registra y ese frame puntúa 0 en todos los ROIs. Lo mismo para fallos de captura o al abrir la cámara.
- **Descartado:** dejar que la excepción se propague.
- **Motivo:** un cierre borra todas las fotos que solo están en RAM.

## 2026-12-18 — Sesión en ViewModel

- **Decisión:** la referencia, las siluetas y las fotos capturadas viven en un `ViewModel`.
- **Descartado:** `rememberSaveable`.
- **Motivo:** un Bitmap y varios JPEG no caben en un Bundle; así girar el teléfono no pierde fotos.
