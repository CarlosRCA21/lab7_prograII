/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package editor.io;

import editor.model.*;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

import static editor.io.ConstantesEdt.*;

public final class EdtReader {

    private EdtReader() {
    }

    private static final class Cabecera {

        short version;
        byte flags;
        long creacion, modificacion;
        int numSecciones;
    }

    private static final class Entrada {

        int tipo;
        long offset;
        int almacenada, original;
    }

    private static final class Contenedor {

        byte[] datos;
        Cabecera cab;
        Map<Integer, Entrada> entradas = new LinkedHashMap<>();

        boolean comprimido() {
            return (cab.flags & BANDERA_COMPRIMIDO) != 0;
        }
    }

    public static DocumentoEdt leer(Path ruta) throws EdtException {
        return deBytes(leerArchivo(ruta));
    }

    public static DocumentoEdt deBytes(byte[] datos) throws EdtException {
        try {
            return construir(abrir(datos, true));
        } catch (EdtException e) {
            throw e;
        } catch (BufferUnderflowException e) {
            throw new ArchivoTruncadoException("Archivo incompleto: una sección termina antes de lo esperado.", e);
        } catch (RuntimeException e) {
            throw new ArchivoCorruptoException("Datos corruptos: " + e, e);
        }
    }

    public static String leerSoloTexto(Path ruta) throws EdtException {
        byte[] datos = leerArchivo(ruta);
        try {
            Contenedor c = abrir(datos, false);
            return leerString(requerida(c, SEC_TEXTO, "texto"), "texto");
        } catch (EdtException e) {
            throw e;
        } catch (BufferUnderflowException e) {
            throw new ArchivoTruncadoException("Archivo incompleto.", e);
        } catch (RuntimeException e) {
            throw new ArchivoCorruptoException("Datos corruptos: " + e, e);
        }
    }

    public static MetadatosEdt leerMetadatos(Path ruta) throws EdtException {
        validarRuta(ruta);
        try (RandomAccessFile raf = new RandomAccessFile(ruta.toFile(), "r")) {
            long tam = raf.length();
            byte[] cabBytes = new byte[(int) Math.min(TAM_CABECERA, tam)];
            raf.readFully(cabBytes);
            Cabecera h = leerCabecera(cabBytes);
            long inicioDatos = inicioDatos(h, tam);
            byte[] indice = new byte[h.numSecciones * TAM_ENTRADA_INDICE];
            raf.seek(TAM_CABECERA);
            raf.readFully(indice);
            Map<Integer, Entrada> mapa = parsearIndice(ByteBuffer.wrap(indice), h, tam);
            Entrada e = mapa.get(SEC_META);
            if (e == null) {
                throw new CampoInvalidoException("Falta la sección de metadatos.");
            }
            byte[] almacenado = new byte[e.almacenada];   // e.almacenada <= tam (validado)
            raf.seek(e.offset);
            raf.readFully(almacenado);
            byte[] meta = (h.flags & BANDERA_COMPRIMIDO) != 0 ? descomprimir(almacenado, e.original) : almacenado;
            ByteBuffer m = ByteBuffer.wrap(meta);
            String autor = leerString(m, "autor"), titulo = leerString(m, "título");
            fin(m, "metadatos");
            return new MetadatosEdt(h.version, (h.flags & BANDERA_COMPRIMIDO) != 0, h.creacion, h.modificacion, autor, titulo);
        } catch (EOFException e) {
            throw new ArchivoTruncadoException("Archivo incompleto.", e);
        } catch (IOException e) {
            throw new EdtException("No se pudo leer el archivo: " + e.getMessage(), e);
        } catch (BufferUnderflowException e) {
            throw new ArchivoTruncadoException("Metadatos incompletos.", e);
        } catch (EdtException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ArchivoCorruptoException("Datos corruptos: " + e, e);
        }
    }

    public static String describirEstructura(byte[] datos) throws EdtException {
        Contenedor c = abrir(datos, false);
        String[] nombres = {"", "Metadatos", "Texto", "Estilos", "Párrafos", "Tablas", "Imágenes"};
        StringBuilder sb = new StringBuilder("| Offset | Bytes | Contenido |\n|---|---|---|\n");
        sb.append("| 0 – 3 | 4 | Magic |\n| 4 – 5 | 2 | Versión = ").append(c.cab.version).append(" |\n");
        sb.append("| 6 | 1 | Banderas = ").append(c.cab.flags).append(" |\n");
        sb.append("| 7 – 14 | 8 | Fecha de creación |\n| 15 – 22 | 8 | Fecha de modificación |\n");
        sb.append("| 23 – 24 | 2 | N.º de secciones = ").append(c.cab.numSecciones).append(" |\n");
        long finIndice = TAM_CABECERA + (long) TAM_ENTRADA_INDICE * c.cab.numSecciones;
        sb.append("| 25 – ").append(finIndice - 1).append(" | ").append(finIndice - TAM_CABECERA).append(" | Índice |\n");
        for (Entrada e : c.entradas.values()) {
            sb.append("| ").append(e.offset).append(" – ").append(e.offset + e.almacenada - 1).append(" | ")
                    .append(e.almacenada).append(" | Sección ").append(nombres[e.tipo]).append(" (original: ")
                    .append(e.original).append(" B) |\n");
        }
        long ini = datos.length - TAM_CRC;
        sb.append("| ").append(ini).append(" – ").append(datos.length - 1).append(" | 4 | CRC32 = 0x")
                .append(String.format("%08X", ByteBuffer.wrap(datos).getInt((int) ini))).append(" |\n");
        return sb.toString();
    }

    private static void validarRuta(Path ruta) throws EdtException {
        if (ruta == null) {
            throw new ArchivoNoEncontradoException("No se indicó ningún archivo.");
        }
        String nombre = ruta.getFileName() == null ? "" : ruta.getFileName().toString();
        if (!nombre.toLowerCase(Locale.ROOT).endsWith(EXTENSION)) {
            throw new ExtensionInvalidaException("El archivo debe tener extensión " + EXTENSION + ": " + nombre);
        }
        if (!Files.isRegularFile(ruta)) {
            throw new ArchivoNoEncontradoException("El archivo no existe: " + ruta);
        }
    }

    private static byte[] leerArchivo(Path ruta) throws EdtException {
        validarRuta(ruta);
        try {
            if (Files.size(ruta) > MAX_ARCHIVO) {
                throw new CampoInvalidoException("Archivo demasiado grande.");
            }
            return Files.readAllBytes(ruta);
        } catch (IOException e) {
            throw new EdtException("No se pudo leer el archivo: " + e.getMessage(), e);
        }
    }

    private static Cabecera leerCabecera(byte[] d) throws EdtException {
        if (d.length < 4) {
            throw new ArchivoTruncadoException("Archivo incompleto: menos de 4 bytes.");
        }
        for (int i = 0; i < 4; i++) {
            if (d[i] != MAGIC[i]) {
                throw new FormatoInvalidoException("No es un archivo EDT (cabecera incorrecta).");
            }
        }
        if (d.length < TAM_CABECERA) {
            throw new ArchivoTruncadoException("Archivo incompleto: cabecera cortada.");
        }
        ByteBuffer bb = ByteBuffer.wrap(d);
        bb.position(4);
        Cabecera h = new Cabecera();
        h.version = bb.getShort();
        if (h.version != VERSION) {
            throw new VersionNoSoportadaException(h.version);
        }
        h.flags = bb.get();
        if ((h.flags & ~(BANDERA_COMPRIMIDO | BANDERA_CIFRADO)) != 0) {
            throw new CampoInvalidoException("Banderas con bits no definidos: " + h.flags);
        }
        if ((h.flags & BANDERA_CIFRADO) != 0) {
            throw new CampoInvalidoException("El cifrado está reservado y no se soporta en la versión 1.");
        }
        h.creacion = bb.getLong();
        h.modificacion = bb.getLong();
        if (h.creacion < 0 || h.modificacion < 0) {
            throw new CampoInvalidoException("Fecha negativa en la cabecera.");
        }
        h.numSecciones = bb.getShort();
        if (h.numSecciones < 1 || h.numSecciones > MAX_SECCIONES) {
            throw new CampoInvalidoException("Número de secciones fuera de 1..16: " + h.numSecciones);
        }
        return h;
    }

    private static long inicioDatos(Cabecera h, long tamArchivo) throws ArchivoTruncadoException {
        long inicio = TAM_CABECERA + (long) TAM_ENTRADA_INDICE * h.numSecciones;
        if (inicio > tamArchivo - TAM_CRC) {
            throw new ArchivoTruncadoException("Archivo incompleto: el índice excede el tamaño.");
        }
        return inicio;
    }

    private static Map<Integer, Entrada> parsearIndice(ByteBuffer bb, Cabecera h, long tam) throws EdtException {
        long finDatos = tam - TAM_CRC;
        long cursor = inicioDatos(h, tam);
        Map<Integer, Entrada> mapa = new LinkedHashMap<>();
        for (int i = 0; i < h.numSecciones; i++) {
            Entrada e = new Entrada();
            e.tipo = bb.get() & 0xFF;
            e.offset = bb.getLong();
            e.almacenada = bb.getInt();
            e.original = bb.getInt();
            if (e.tipo < SEC_META || e.tipo > SEC_IMAGENES) {
                throw new CampoInvalidoException("Tipo de sección desconocido: " + e.tipo);
            }
            if (mapa.containsKey(e.tipo)) {
                throw new CampoInvalidoException("Sección repetida: " + e.tipo);
            }
            if (e.almacenada < 0 || e.original < 0 || e.original > MAX_LONG_ORIGINAL) {
                throw new CampoInvalidoException("Longitud de sección fuera de rango (tipo " + e.tipo + ").");
            }
            if (e.offset < 0) {
                throw new CampoInvalidoException("Offset negativo (tipo " + e.tipo + ").");
            }
            if (e.offset > finDatos || e.almacenada > finDatos - e.offset) {
                throw new ArchivoTruncadoException("Archivo incompleto: la sección " + e.tipo + " excede el tamaño del archivo.");
            }
            if (e.offset != cursor) {
                throw new CampoInvalidoException("Offset inesperado en la sección " + e.tipo + ".");
            }
            if ((h.flags & BANDERA_COMPRIMIDO) == 0 && e.almacenada != e.original) {
                throw new CampoInvalidoException("Longitudes distintas en una sección sin comprimir.");
            }
            cursor += e.almacenada;
            mapa.put(e.tipo, e);
        }
        if (cursor != finDatos) {
            throw new CampoInvalidoException("Bytes sobrantes entre las secciones y el CRC.");
        }
        return mapa;
    }

    private static Contenedor abrir(byte[] d, boolean verificarCrc) throws EdtException {
        Contenedor c = new Contenedor();
        c.datos = d;
        c.cab = leerCabecera(Arrays.copyOf(d, Math.min(d.length, TAM_CABECERA)));
        ByteBuffer bb = ByteBuffer.wrap(d);
        bb.position(TAM_CABECERA);
        c.entradas = parsearIndice(bb, c.cab, d.length);
        if (verificarCrc) {
            CRC32 crc = new CRC32();
            crc.update(d, TAM_CABECERA, d.length - TAM_CRC - TAM_CABECERA);
            if ((int) crc.getValue() != bb.getInt(d.length - TAM_CRC)) {
                throw new ArchivoCorruptoException("El CRC32 no coincide: el archivo está dañado.");
            }
        }
        return c;
    }

    private static byte[] contenido(Contenedor c, int tipo) throws EdtException {
        Entrada e = c.entradas.get(tipo);
        if (e == null) {
            return null;
        }
        byte[] alm = Arrays.copyOfRange(c.datos, (int) e.offset, (int) e.offset + e.almacenada);
        return c.comprimido() ? descomprimir(alm, e.original) : alm;
    }

    private static ByteBuffer requerida(Contenedor c, int tipo, String nombre) throws EdtException {
        byte[] b = contenido(c, tipo);
        if (b == null) {
            throw new CampoInvalidoException("Falta la sección obligatoria: " + nombre);
        }
        return ByteBuffer.wrap(b);
    }

    /**
     * Descomprime con tope: nunca produce más de 'original' bytes (evita bombas
     * de compresión).
     */
    private static byte[] descomprimir(byte[] almacenado, int original) throws ArchivoCorruptoException {
        Inflater inf = new Inflater();
        try {
            inf.setInput(almacenado);
            ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(original, 1 << 16));
            byte[] buf = new byte[8192];
            long total = 0;
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n == 0 && !inf.finished()) {
                    throw new ArchivoCorruptoException("Datos comprimidos incompletos o inválidos.");
                }
                total += n;
                if (total > original) {
                    throw new ArchivoCorruptoException("Los datos descomprimidos exceden la longitud original.");
                }
                out.write(buf, 0, n);
            }
            if (total != original || inf.getRemaining() > 0) {
                throw new ArchivoCorruptoException("La longitud descomprimida no coincide con la original.");
            }
            return out.toByteArray();
        } catch (DataFormatException e) {
            throw new ArchivoCorruptoException("Datos comprimidos inválidos: " + e.getMessage(), e);
        } finally {
            inf.end();
        }
    }

    // =====================  Deserialización de secciones  =====================
    private static DocumentoEdt construir(Contenedor c) throws EdtException {
        DocumentoEdt doc = new DocumentoEdt();
        doc.setFechaCreacion(c.cab.creacion);
        doc.setFechaModificacion(c.cab.modificacion);

        ByteBuffer m = requerida(c, SEC_META, "metadatos");
        doc.setAutor(leerString(m, "autor"));
        doc.setTitulo(leerString(m, "título"));
        fin(m, "metadatos");

        ByteBuffer t = requerida(c, SEC_TEXTO, "texto");
        String texto = leerString(t, "texto");
        fin(t, "texto");
        doc.setTexto(texto);

        ByteBuffer e = requerida(c, SEC_ESTILOS, "estilos");
        int nRuns = leerConteo(e, MIN_BYTES_RUN, "runs");
        doc.setRuns(leerRuns(e, nRuns, texto.length()));
        fin(e, "estilos");

        ByteBuffer p = requerida(c, SEC_PARRAFOS, "párrafos");
        int nPar = leerConteo(p, MIN_BYTES_PARRAFO, "párrafos");
        List<Parrafo> parrafos = new ArrayList<>(nPar);
        for (int i = 0; i < nPar; i++) {
            int inicio = p.getInt();
            byte alin = p.get();
            float il = p.getFloat();
            byte lista = p.get();
            if (inicio < 0 || inicio > texto.length()) {
                throw new CampoInvalidoException("Párrafo con inicio fuera del texto: " + inicio);
            }
            if (alin < 0 || alin > 3) {
                throw new CampoInvalidoException("Alineación inválida: " + alin);
            }
            if (Float.isNaN(il) || il < 0 || il > MAX_INTERLINEADO) {
                throw new CampoInvalidoException("Interlineado inválido: " + il);
            }
            if (lista < 0 || lista > 2) {
                throw new CampoInvalidoException("Tipo de lista inválido: " + lista);
            }
            parrafos.add(new Parrafo(inicio, alin, il, lista));
        }
        fin(p, "párrafos");
        doc.setParrafos(parrafos);

        byte[] tb = contenido(c, SEC_TABLAS);
        if (tb != null) {
            ByteBuffer tt = ByteBuffer.wrap(tb);
            doc.setTablas(leerTablas(tt, texto));
            fin(tt, "tablas");
        }
        return doc;   // SEC_IMAGENES (bonus) se ignora en v1
    }

    private static List<TablaEdt> leerTablas(ByteBuffer bb, String texto) throws EdtException {
        int n = bb.getShort();
        if (n < 0 || (long) n * MIN_BYTES_TABLA > bb.remaining()) {
            throw new CampoInvalidoException("Número de tablas inválido: " + n);
        }
        List<TablaEdt> tablas = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            int pos = bb.getInt();
            int filas = bb.getShort(), cols = bb.getShort();
            if (filas < 1 || filas > MAX_FILAS || cols < 1 || cols > MAX_COLUMNAS) {
                throw new CampoInvalidoException("Dimensiones de tabla inválidas: " + filas + "x" + cols);
            }
            if (pos < 0 || pos >= texto.length() || texto.charAt(pos) != MARCADOR_TABLA) {
                throw new CampoInvalidoException("La tabla no está sobre un carácter U+FFFC (posición " + pos + ").");
            }
            if ((long) cols * 2 + (long) filas * cols * MIN_BYTES_CELDA > bb.remaining()) {
                throw new ArchivoTruncadoException("Archivo incompleto: faltan datos de la tabla.");
            }
            TablaEdt t = new TablaEdt(pos, filas, cols);
            for (int c = 0; c < cols; c++) {
                short ancho = bb.getShort();
                if (ancho < 1 || ancho > MAX_ANCHO_COLUMNA) {
                    throw new CampoInvalidoException("Ancho de columna inválido: " + ancho);
                }
                t.setAncho(c, ancho);
            }
            for (int f = 0; f < filas; f++) {
                for (int c = 0; c < cols; c++) {
                    Celda ce = t.getCelda(f, c);
                    ce.setColorFondo(leerRgb(bb));
                    byte alin = bb.get();
                    if (alin < 0 || alin > 3) {
                        throw new CampoInvalidoException("Alineación de celda inválida: " + alin);
                    }
                    ce.setAlineacion(alin);
                    ce.setTexto(leerString(bb, "texto de celda"));
                    int nr = leerConteo(bb, MIN_BYTES_RUN, "runs de celda");
                    ce.setRuns(leerRuns(bb, nr, ce.getTexto().length()));
                }
            }
            tablas.add(t);
        }
        return tablas;
    }

    private static List<Run> leerRuns(ByteBuffer bb, int n, int longTexto) throws CampoInvalidoException {
        List<Run> runs = new ArrayList<>(n);   // n <= restantes / 21: acotado
        for (int i = 0; i < n; i++) {
            int inicio = bb.getInt(), longitud = bb.getInt();
            String fuente = leerString(bb, "fuente");
            short tam = bb.getShort();
            byte fl = bb.get();
            int color = leerRgb(bb), resaltado = leerRgb(bb);
            if (inicio < 0 || longitud < 0 || (long) inicio + longitud > longTexto) {
                throw new CampoInvalidoException("Run fuera del texto: inicio=" + inicio + " longitud=" + longitud);
            }
            if (tam < MIN_FUENTE || tam > MAX_FUENTE) {
                throw new CampoInvalidoException("Tamaño de fuente fuera de 6..200: " + tam);
            }
            if ((fl & ~ESTILOS_VALIDOS) != 0) {
                throw new CampoInvalidoException("Banderas de estilo no definidas: " + fl);
            }
            runs.add(new Run(inicio, longitud, fuente, tam, fl, color, resaltado));
        }
        return runs;
    }

    private static int leerConteo(ByteBuffer bb, int minBytes, String campo) throws CampoInvalidoException {
        int n = bb.getInt();
        if (n < 0 || (long) n * minBytes > bb.remaining()) {
            throw new CampoInvalidoException("Cantidad de " + campo + " inválida: " + n);
        }
        return n;
    }

    private static int leerRgb(ByteBuffer bb) {
        int r = bb.get() & 0xFF, g = bb.get() & 0xFF, b = bb.get() & 0xFF;
        return (r << 16) | (g << 8) | b;
    }

    static String leerString(ByteBuffer bb, String campo) throws CampoInvalidoException {
        int n = bb.getInt();
        if (n < 0 || n > bb.remaining()) {
            throw new CampoInvalidoException("Longitud inválida en «" + campo + "»: " + n);
        }
        byte[] b = new byte[n];
        bb.get(b);
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(b)).toString();
        } catch (CharacterCodingException e) {
            throw new CampoInvalidoException("UTF-8 inválido en «" + campo + "».");
        }
    }

    private static void fin(ByteBuffer bb, String seccion) throws CampoInvalidoException {
        if (bb.hasRemaining()) {
            throw new CampoInvalidoException("Bytes sobrantes en la sección " + seccion + ".");
        }
    }
}
