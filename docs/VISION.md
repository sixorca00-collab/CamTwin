# Visión de CamTwin

## Qué es

CamTwin es una app Android para recrear fotos. Cargas una foto de referencia, marcas con recuadros (ROIs) a cada persona que quieres imitar y la app muestra sus siluetas sobre el visor de la cámara. Cuando todos los sujetos encajan en su silueta con al menos un 80 % de similitud, arranca una cuenta regresiva y dispara la foto sola.

## Para quién

Para quien quiere repetir una foto antigua (la misma pose años después, la misma escena con amigos, un antes y después) sin depender de que alguien detrás de la cámara diga "un poco más a la izquierda". Sirve con una o varias personas, con cámara frontal o trasera y con trípode o a mano.

## Restricciones y por qué existen

- **100 % offline.** Sin permiso `INTERNET`, sin servidores, sin PC conectada. Las fotos son personales y no tienen por qué salir del teléfono. Además la app tiene que funcionar donde se hizo la foto original, que muchas veces no tiene cobertura.
- **Sin IA.** Nada de redes neuronales ni modelos preentrenados (ML Kit, MediaPipe, TFLite, ONNX...). Toda la detección es visión por computadora clásica con OpenCV: umbralizado, morfología, contornos y geometría dentro de cada recuadro. Es predecible, depurable, ligera y no arrastra modelos de cientos de MB.
- **Fotos solo en RAM.** Lo que se captura vive en memoria hasta que el usuario pulsa **Descargar**. Si pulsa **Descartar** o cierra la app, desaparece. Nada se escribe en disco sin una decisión explícita.
- **APK autónomo.** OpenCV va empaquetado dentro del APK; no hace falta instalar nada más en el teléfono.
- **Android 8.0+ (API 26).**

## Lo que no es

No es un editor de fotos, no sube nada a la nube y no "adivina" poses con modelos. Si el recuadro está mal dibujado o el fondo es confuso, el usuario ajusta los sliders o captura un fondo vacío; la app no intenta suplirlo con inferencia.

La especificación técnica completa está en [SPEC_RECREADORA_FOTOS.md](SPEC_RECREADORA_FOTOS.md).
