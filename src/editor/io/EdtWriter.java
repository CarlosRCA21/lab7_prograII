/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package editor.io;

import editor.model.*;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

import static editor.io.ConstantesEdt.*;

public final class EdtWriter {

    private EdtWriter() {
    }

    public static void escribir(DocumentoEdt doc, Path ruta) throws EdtException {
        escribir(doc, ruta, false);
    }

    public static void escribir(DocumentoEdt doc, Path ruta, boolean comprimir) throws EdtException {
        if (doc == null || ruta == null) {
            throw new CampoInvalidoException("Documento o ruta nulos.");
        }
        String nombre = ruta.getFileName() == null ? "" : ruta.getFileName().toString();
        if (!nombre.toLowerCase(Locale.ROOT).endsWith(EXTENSION)) {
            throw new ExtensionInvalidaException("El archivo debe tener extensión " + EXTENSION + ": " + nombre);
        }
        long ahora = System.currentTimeMillis();
        if (doc.getFechaCreacion() == 0) {
            doc.setFechaCreacion(ahora);
        }
        doc.setFechaModificacion(ahora);
        byte[] bytes = aBytes(doc, comprimir);
        try {
            Files.write(ruta, bytes);
        } catch (IOException e) {
            throw new EdtException("No se pudo escribir el archivo: " + e.getMessage(), e);
        }
    }

    public static byte[] aBytes(DocumentoEdt doc) throws EdtException {
        return aBytes(doc, false);
    }

    public static byte[] aBytes(DocumentoEdt doc, boolean comprimir) throws EdtException {
        if (doc == null) {
            throw new CampoInvalidoException("Documento nulo.");
        }
        validar(doc);
        try {
            int[] tipos = {SEC_META, SEC_TEXTO, SEC_ESTILOS, SEC_PARRAFOS, SEC_TABLAS};
            byte[][] originales = {meta(doc), texto(doc), estilos(doc), parrafos(doc), tablas(doc)};
            int n = tipos.length;
            byte[][] almacenadas = new byte[n][];
            for (int i = 0; i < n; i++) {
                if (originales[i].length > MAX_LONG_ORIGINAL) {
                    throw new CampoInvalidoException("Documento demasiado grande (sección " + tipos[i] + ").");
                }
                almacenadas[i] = comprimir ? comprimirBytes(originales[i]) : originales[i];
            }

            ByteArrayOutputStream bloque = new ByteArrayOutputStream();
            DataOutputStream b = new DataOutputStream(bloque);
            long offset = TAM_CABECERA + (long) TAM_ENTRADA_INDICE * n;
            for (int i = 0; i < n; i++) {
                b.writeByte(tipos[i]);
                b.writeLong(offset);
                b.writeInt(almacenadas[i].length);
                b.writeInt(originales[i].length);
                offset += almacenadas[i].length;
            }
            for (int i = 0; i < n; i++) {
                b.write(almacenadas[i]);
            }
            byte[] bytesBloque = bloque.toByteArray();

            CRC32 crc = new CRC32();
            crc.update(bytesBloque);

            ByteArrayOutputStream salida = new ByteArrayOutputStream(TAM_CABECERA + bytesBloque.length + TAM_CRC);
            DataOutputStream d = new DataOutputStream(salida);
            d.write(MAGIC);
            d.writeShort(VERSION);
            d.writeByte(comprimir ? BANDERA_COMPRIMIDO : 0);
            d.writeLong(doc.getFechaCreacion());
            d.writeLong(doc.getFechaModificacion());
            d.writeShort(n);
            d.write(bytesBloque);
            d.writeInt((int) crc.getValue());
            return salida.toByteArray();
        } catch (IOException e) {
            throw new EdtException("Error al serializar: " + e.getMessage(), e);
        }
    }

    private static byte[] meta(DocumentoEdt doc) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bo);
        escribirString(out, doc.getAutor());
        escribirString(out, doc.getTitulo());
        return bo.toByteArray();
    }

    private static byte[] texto(DocumentoEdt doc) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        escribirString(new DataOutputStream(bo), doc.getTexto());
        return bo.toByteArray();
    }

    private static byte[] estilos(DocumentoEdt doc) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bo);
        out.writeInt(doc.getRuns().size());
        escribirRuns(out, doc.getRuns());
        return bo.toByteArray();
    }

    private static byte[] parrafos(DocumentoEdt doc) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bo);
        out.writeInt(doc.getParrafos().size());
        for (Parrafo p : doc.getParrafos()) {
            out.writeInt(p.getInicio());
            out.writeByte(p.getAlineacion());
            out.writeFloat(p.getInterlineado());
            out.writeByte(p.getTipoLista());
        }
        return bo.toByteArray();
    }

    private static byte[] tablas(DocumentoEdt doc) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bo);
        out.writeShort(doc.getTablas().size());
        for (TablaEdt t : doc.getTablas()) {
            out.writeInt(t.getPosicion());
            out.writeShort(t.getFilas());
            out.writeShort(t.getColumnas());
            for (int c = 0; c < t.getColumnas(); c++) {
                out.writeShort(t.getAncho(c));
            }
            for (int f = 0; f < t.getFilas(); f++) {
                for (int c = 0; c < t.getColumnas(); c++) {
                    Celda ce = t.getCelda(f, c);
                    escribirRgb(out, ce.getColorFondo());
                    out.writeByte(ce.getAlineacion());
                    escribirString(out, ce.getTexto());
                    out.writeInt(ce.getRuns().size());
                    escribirRuns(out, ce.getRuns());
                }
            }
        }
        return bo.toByteArray();
    }

    private static void escribirRuns(DataOutputStream out, List<Run> runs) throws IOException {
        for (Run r : runs) {
            out.writeInt(r.getInicio());
            out.writeInt(r.getLongitud());
            escribirString(out, r.getFuente());
            out.writeShort(r.getTamano());
            out.writeByte(r.getBanderas());
            escribirRgb(out, r.getColor());
            escribirRgb(out, r.getResaltado());
        }
    }

    static void escribirString(DataOutputStream out, String s) throws IOException {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        out.writeInt(b.length);
        out.write(b);
    }

    static void escribirRgb(DataOutputStream out, int rgb) throws IOException {
        out.write((rgb >> 16) & 0xFF);
        out.write((rgb >> 8) & 0xFF);
        out.write(rgb & 0xFF);
    }

    static byte[] comprimirBytes(byte[] datos) {
        Deflater def = new Deflater(Deflater.DEFAULT_COMPRESSION);
        try {
            def.setInput(datos);
            def.finish();
            ByteArrayOutputStream bo = new ByteArrayOutputStream(Math.max(32, datos.length / 2));
            byte[] buf = new byte[8192];
            while (!def.finished()) {
                int n = def.deflate(buf);
                bo.write(buf, 0, n);
            }
            return bo.toByteArray();
        } finally {
            def.end();
        }
    }

        private static void validar(DocumentoEdt doc) throws CampoInvalidoException {
        int len = doc.getTexto().length();
        validarRuns(doc.getRuns(), len, "run");
        for (Parrafo p : doc.getParrafos()) {
            if (p.getInicio() < 0 || p.getInicio() > len) {
                throw new CampoInvalidoException("Párrafo con inicio fuera del texto: " + p);
            }
            if (p.getAlineacion() < 0 || p.getAlineacion() > 3) {
                throw new CampoInvalidoException("Alineación inválida: " + p);
            }
            float il = p.getInterlineado();
            if (Float.isNaN(il) || il < 0 || il > MAX_INTERLINEADO) {
                throw new CampoInvalidoException("Interlineado inválido: " + p);
            }
            if (p.getTipoLista() < 0 || p.getTipoLista() > 2) {
                throw new CampoInvalidoException("Tipo de lista inválido: " + p);
            }
        }
        if (doc.getTablas().size() > Short.MAX_VALUE) {
            throw new CampoInvalidoException("Demasiadas tablas.");
        }
        for (TablaEdt t : doc.getTablas()) {
            if (t.getFilas() > MAX_FILAS || t.getColumnas() > MAX_COLUMNAS) {
                throw new CampoInvalidoException("Tabla fuera de límites (máx. 50 x 20): " + t.getFilas() + "x" + t.getColumnas());
            }
            int pos = t.getPosicion();
            if (pos < 0 || pos >= len || doc.getTexto().charAt(pos) != MARCADOR_TABLA) {
                throw new CampoInvalidoException("La tabla no está sobre un carácter U+FFFC (posición " + pos + ").");
            }
            for (int c = 0; c < t.getColumnas(); c++) {
                if (t.getAncho(c) < 1 || t.getAncho(c) > MAX_ANCHO_COLUMNA) {
                    throw new CampoInvalidoException("Ancho de columna inválido.");
                }
            }
            for (int f = 0; f < t.getFilas(); f++) {
                for (int c = 0; c < t.getColumnas(); c++) {
                    Celda ce = t.getCelda(f, c);
                    if (ce.getAlineacion() < 0 || ce.getAlineacion() > 3) {
                        throw new CampoInvalidoException("Alineación de celda inválida.");
                    }
                    if (ce.getColorFondo() < 0 || ce.getColorFondo() > 0xFFFFFF) {
                        throw new CampoInvalidoException("Color de celda inválido.");
                    }
                    validarRuns(ce.getRuns(), ce.getTexto().length(), "run de celda");
                }
            }
        }
    }

    private static void validarRuns(List<Run> runs, int longTexto, String que) throws CampoInvalidoException {
        for (Run r : runs) {
            if (r.getInicio() < 0 || r.getLongitud() < 0 || (long) r.getInicio() + r.getLongitud() > longTexto) {
                throw new CampoInvalidoException("El " + que + " se sale del texto: " + r);
            }
            if (r.getTamano() < MIN_FUENTE || r.getTamano() > MAX_FUENTE) {
                throw new CampoInvalidoException("Tamaño de fuente fuera de 6..200: " + r);
            }
            if ((r.getBanderas() & ~ESTILOS_VALIDOS) != 0) {
                throw new CampoInvalidoException("Banderas de estilo no definidas: " + r);
            }
            if (r.getColor() < 0 || r.getColor() > 0xFFFFFF || r.getResaltado() < 0 || r.getResaltado() > 0xFFFFFF) {
                throw new CampoInvalidoException("Color fuera de 0xRRGGBB: " + r);
            }
        }
    }
}
