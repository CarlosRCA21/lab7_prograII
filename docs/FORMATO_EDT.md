# Formato EDT — versión 1

Este documento describe **exactamente** cómo el editor escribe y lee los archivos `.edt`.
El formato es el que está escrito aquí: `EdtWriter` lo escribe y `EdtReader` lo valida campo por campo.

## 1. Reglas generales

| Regla | Valor |
|---|---|
| Orden de bytes | Big-endian (el de `DataOutputStream` / `ByteBuffer`) |
| Strings | `int` con la longitud en bytes + bytes **UTF-8 estándar**. Nunca se usa `writeUTF`. |
| Posiciones y longitudes de texto | En caracteres Java (UTF-16), igual que `JTextPane`. Un emoji como 😀 ocupa 2. |
| Colores | 3 bytes: R, G, B (0 a 255) |
| Extensión | `.edt` (sin distinguir mayúsculas). Cualquier otra se rechaza al leer y al guardar. |
| Tamaño máximo de archivo | 256 MB |

## 2. Estructura del archivo

```
+-----------+------------------+---------------------------------+---------+
| Cabecera  | Índice           | Secciones                       | CRC32   |
| 25 bytes  | 17 bytes x N     | Metadatos, Texto, Estilos, ...  | 4 bytes |
+-----------+------------------+---------------------------------+---------+
```

### 2.1 Cabecera (25 bytes)

| Offset | Tamaño | Campo | Valor |
|---|---|---|---|
| 0 – 3 | 4 B | Magic | `45 44 54 00` («EDT» + byte nulo) |
| 4 – 5 | 2 B (short) | Versión | `1` |
| 6 | 1 B | Banderas | bit 0 = secciones comprimidas, bit 1 = cifradas. Los demás bits deben ser 0. |
| 7 – 14 | 8 B (long) | Fecha de creación | milisegundos desde 1970 (≥ 0) |
| 15 – 22 | 8 B (long) | Fecha de modificación | milisegundos desde 1970 (≥ 0) |
| 23 – 24 | 2 B (short) | N.º de secciones | 1 a 16 (el editor siempre escribe 5) |

### 2.2 Índice (17 bytes por sección)

| Bytes dentro de la entrada | Campo |
|---|---|
| 0 | Tipo de sección (1 B) |
| 1 – 8 | Offset desde el inicio del archivo (long) |
| 9 – 12 | Longitud almacenada (int): lo que ocupa en disco |
| 13 – 16 | Longitud original (int): antes de comprimir (0 a 64 MB) |

Tipos de sección: `1` Metadatos, `2` Texto, `3` Estilos, `4` Párrafos, `5` Tablas, `6` Imágenes (reservado).

El editor escribe siempre las secciones en el orden 1, 2, 3, 4, 5, **una detrás de otra y sin huecos**.

### 2.3 Pie

| Tamaño | Campo |
|---|---|
| 4 B (int) | CRC32 de **todos los bytes desde el 25 hasta antes del pie** (índice + secciones, tal como están en disco). No cubre la cabecera. |

Como el CRC no cubre la cabecera, al volver a guardar solo cambian los 8 bytes de la fecha de modificación (offsets 15 – 22) y el CRC se mantiene igual.

## 3. Contenido de cada sección

### 3.1 Metadatos (tipo 1)
| Campo | Tipo |
|---|---|
| Autor | string |
| Título | string |

### 3.2 Texto (tipo 2)
| Campo | Tipo |
|---|---|
| Texto completo | string (int con longitud en bytes + bytes UTF-8) |

### 3.3 Estilos (tipo 3)
`int` con el número de runs y, por cada run (mínimo 21 bytes):

| Campo | Tipo | Rango válido |
|---|---|---|
| Inicio | int | 0 ≤ inicio, inicio + longitud ≤ largo del texto |
| Longitud | int | ≥ 0 |
| Fuente | string | nombre de la familia tipográfica |
| Tamaño | short | 6 a 200 (la barra solo permite 8 a 72) |
| Banderas | byte | bit 0 negrita, bit 1 cursiva, bit 2 subrayado, bit 3 tachado. Bits 4 – 7 deben ser 0. |
| Color | 3 B | R, G, B |
| Resaltado | 3 B | **Fijado en esta versión: siempre `00 00 00`.** Se escribe para respetar la estructura, pero el lector lo ignora porque el editor no tiene color de resaltado. |

### 3.4 Párrafos (tipo 4)
`int` con el número de párrafos y, por cada párrafo (10 bytes):

| Campo | Tipo | Rango válido |
|---|---|---|
| Inicio | int | 0 a largo del texto |
| Alineación | byte | 0 izquierda, 1 centro, 2 derecha, 3 justificado |
| Interlineado | float | 0 a 10 (no NaN) |
| Tipo de lista | byte | 0 ninguna, 1 viñeta, 2 numerada. **Fijado en esta versión: el editor siempre escribe 0** (no tiene listas). |

### 3.5 Tablas (tipo 5)
| Campo | Tipo |
|---|---|
| N.º de tablas | short |

**Fijado en esta versión:** el equipo no implementó tablas (nivel B opcional para equipos de 3). El editor siempre escribe esta sección con `0` tablas (2 bytes: `00 00`). Si el lector encuentra un número distinto de 0, rechaza el archivo con `CampoInvalidoException` sin reservar memoria.

### 3.6 Imágenes (tipo 6)
Reservado. El editor no la escribe.

## 4. Orden de procesamiento

**Al escribir**, para cada sección:
1. Serializar a bytes (longitud original).
2. Si la bandera 0 está activa, comprimir con `Deflater` (nivel por defecto). Lo que queda es la longitud almacenada.
3. Cifrado (bandera 1): **reservado, no se implementa en la versión 1.**

Luego se arma el índice, se calcula el CRC32 sobre índice + secciones y se escribe: cabecera, índice, secciones, CRC.

**Al leer:**
1. Validar extensión `.edt` y que el archivo exista.
2. Validar magic → versión → banderas → fechas → número de secciones.
3. Validar cada entrada del índice contra el tamaño real del archivo.
4. Verificar el CRC32.
5. Descomprimir si la bandera 0 está activa (la longitud descomprimida debe ser exactamente la original).
6. Deserializar cada sección validando cada campo con los rangos de arriba.

Si una sección sin comprimir tiene longitud almacenada distinta de la original, el archivo se rechaza.

## 5. Validación de rangos (evita `OutOfMemoryError`)

Todo valor leído se valida **antes** de crear arreglos u objetos:

| Campo | Rango válido | Si no cumple |
|---|---|---|
| Número de secciones | 1 a 16 | `CampoInvalidoException` |
| Tipo de sección | 1 a 6, sin repetir | `CampoInvalidoException` |
| Offset de cada sección | igual al final de la sección anterior (sin huecos) | `CampoInvalidoException` |
| Offset + longitud almacenada | ≤ tamaño real del archivo − 4 | `ArchivoTruncadoException` |
| Longitud original | 0 a 64 MB | `CampoInvalidoException` |
| N.º de runs / párrafos | ≥ 0 y que quepan en los bytes que quedan de la sección (21 B por run, 10 B por párrafo) | `CampoInvalidoException` |
| Longitud de cada string | ≥ 0 y ≤ bytes restantes, UTF-8 válido | `CampoInvalidoException` |
| Inicio y longitud de un run | dentro del texto | `CampoInvalidoException` |
| Tamaño de fuente | 6 a 200 | `CampoInvalidoException` |
| Banderas de cabecera y de estilo | solo bits definidos | `CampoInvalidoException` |
| Bytes sobrantes | ni en una sección ni entre la última sección y el CRC | `CampoInvalidoException` |

## 6. Errores

| Caso | Excepción | Mensaje / comportamiento |
|---|---|---|
| El archivo no existe | `ArchivoNoEncontradoException` | Mensaje claro; el editor no se cierra |
| Extensión distinta de `.edt` | `ExtensionInvalidaException` | Se rechaza con aviso |
| Magic incorrecto | `FormatoInvalidoException` | «No es un archivo EDT» |
| Versión distinta de 1 | `VersionNoSoportadaException` | Muestra la versión encontrada |
| Archivo cortado | `ArchivoTruncadoException` | «Archivo incompleto» |
| CRC32 no coincide | `ArchivoCorruptoException` | Avisa y ofrece cargar solo el texto si es legible |
| Campo fuera de rango | `CampoInvalidoException` | Se rechaza sin reservar memoria |

Todas heredan de `EdtException`. El lector nunca deja escapar `NullPointerException`, `NegativeArraySizeException` ni `OutOfMemoryError`: lo comprueban las pruebas de «regla de oro» en `EdtErroresTest` (cortar el archivo en cada posición, invertir cada byte y leer basura aleatoria).

## 7. Tabla de offsets reales — `muestras/ejemplo1.edt` (363 bytes, sin comprimir)

| Offset | Bytes | Contenido |
|---|---|---|
| 0 – 3 | 4 | Magic `45 44 54 00` |
| 4 – 5 | 2 | Versión = `00 01` |
| 6 | 1 | Banderas = `00` (sin comprimir) |
| 7 – 14 | 8 | Fecha de creación = `00 00 01 9A C9 79 E4 00` (1764316800000) |
| 15 – 22 | 8 | Fecha de modificación = `00 00 01 9A C9 B0 D2 80` (1764320400000) |
| 23 – 24 | 2 | N.º de secciones = `00 05` |
| 25 – 109 | 85 (5 × 17) | Índice |
| 110 – 137 | 28 | Sección Metadatos: autor «Equipo Lab7» (4 + 11 B) y título «Ejemplo 1» (4 + 9 B) |
| 138 – 236 | 99 | Sección Texto: 4 B de longitud + 95 B de texto UTF-8 |
| 237 – 322 | 86 | Sección Estilos: 3 runs |
| 323 – 356 | 34 | Sección Párrafos: 3 párrafos (4 + 3 × 10 B) |
| 357 – 358 | 2 | Sección Tablas: 0 tablas |
| 359 – 362 | 4 | CRC32 = `55 A4 30 CA` |

Entradas del índice tal como están en el archivo:

| Posición | Bytes | Tipo | Offset | Almacenada | Original |
|---|---|---|---|---|---|
| 25 – 41 | `01 00 00 00 00 00 00 00 6E 00 00 00 1C 00 00 00 1C` | 1 Metadatos | 110 | 28 | 28 |
| 42 – 58 | `02 00 00 00 00 00 00 00 8A 00 00 00 63 00 00 00 63` | 2 Texto | 138 | 99 | 99 |
| 59 – 75 | `03 00 00 00 00 00 00 00 ED 00 00 00 56 00 00 00 56` | 3 Estilos | 237 | 86 | 86 |
| 76 – 92 | `04 00 00 00 00 00 00 01 43 00 00 00 22 00 00 00 22` | 4 Párrafos | 323 | 34 | 34 |
| 93 – 109 | `05 00 00 00 00 00 00 01 65 00 00 00 02 00 00 00 02` | 5 Tablas | 357 | 2 | 2 |

### Mismo documento comprimido — `muestras/ejemplo2.edt` (bandera 0 activa)

`ejemplo2.edt` tiene un texto largo con tildes, ñ y emojis. Comprimido ocupa **703 bytes**; sin comprimir ocuparía **3586 bytes**.

| Offset | Bytes | Contenido |
|---|---|---|
| 0 – 24 | 25 | Cabecera (banderas = `01`) |
| 25 – 109 | 85 | Índice |
| 110 – 180 | 71 | Metadatos (original: 63 B) |
| 181 – 461 | 281 | Texto (original: 2885 B) |
| 462 – 546 | 85 | Estilos (original: 98 B) |
| 547 – 688 | 142 | Párrafos (original: 424 B) |
| 689 – 698 | 10 | Tablas (original: 2 B) |
| 699 – 702 | 4 | CRC32 |

Las secciones muy pequeñas (metadatos, tablas) crecen al comprimir porque `Deflater` agrega su propia cabecera; el texto, que es lo más grande, baja de 2885 a 281 bytes.

## 8. Archivos relacionados

- **Autoguardado (`.edt.bak`)**: usa exactamente este mismo formato. Se guarda junto al documento (`informe.edt.bak`) o, si el documento no tiene nombre, como `sin_titulo.edt.bak` en la carpeta del programa.
- **Visor hexadecimal** (Herramientas → Ver estructura): colorea cada bloque de esta tabla usando el índice y tiene un botón para copiar la tabla de offsets de cualquier archivo.
- **Muestras dañadas** (`muestras/dañados/`): `truncado.edt`, `byte_alterado.edt`, `extension_cambiada.txt`, `magic_falso.edt`, `version_futura.edt`, `runs_absurdos.edt`. Se regeneran con `test/Muestras.java`.
