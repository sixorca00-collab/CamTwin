package com.personal.camtwin.capture

class NotEnoughMemoryException : RuntimeException("memoria insuficiente para otra foto")

// Bitmap decodificado + copia rotada en memoria nativa; JPEG de entrada y salida con holgura en el heap de Java
fun hasRoomForCapture(pixels: Long, javaHeapFree: Long, nativeHeadroom: Long): Boolean =
    nativeHeadroom >= pixels * 4 * 2 && javaHeapFree >= pixels * 2
