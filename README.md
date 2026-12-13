# CamTwin

App Android para recrear fotos: cargas una foto de referencia, marcas a cada persona con un recuadro y la cámara dispara sola cuando todos encajan en su silueta con al menos un 80 % de similitud. Funciona 100 % offline, sin IA (visión clásica con OpenCV) y las fotos solo salen de la RAM cuando pulsas Descargar.

## Estado

En desarrollo. Todavía no hay código ni proyecto Gradle; los pasos de compilación de abajo son los previstos.

## Requisitos

- Teléfono con Android 8.0 (API 26) o superior.
- Para compilar: JDK y Android SDK.

## Compilar el APK

```bash
./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/`.

## Instalar

Con el teléfono conectado y la depuración USB activada:

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

También puedes copiar el APK al teléfono e instalarlo desde el gestor de archivos (hay que permitir la instalación de orígenes desconocidos).

## Documentación

- [Visión](docs/VISION.md)
- [Decisiones](docs/DECISIONES.md)
- [Especificación técnica](docs/SPEC_RECREADORA_FOTOS.md)
