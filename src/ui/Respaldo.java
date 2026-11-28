package ui;

import io.ArchivoNoEncontradoException;
import io.CampoInvalidoException;
import io.ConstantesEdt;
import io.EdtException;
import io.EdtReader;
import io.EdtWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import model.DocumentoEdt;

public class Respaldo {

    public static final String EXTENSION = ".bak";
    public static final String SIN_TITULO = "sin_titulo.edt";

    public static File archivoPara(File documento) {
        if (documento == null) {
            return new File(System.getProperty("user.dir"), SIN_TITULO + EXTENSION);
        }
        return new File(documento.getPath() + EXTENSION);
    }

    public static void guardar(DocumentoEdt doc, File respaldo) throws EdtException {
        byte[] bytes = EdtWriter.aBytes(doc);
        File temporal = new File(respaldo.getPath() + ".tmp");
        try (FileOutputStream salida = new FileOutputStream(temporal)) {
            salida.write(bytes);
        } catch (IOException e) {
            throw new EdtException("No se pudo escribir el respaldo: " + e.getMessage(), e);
        }
        if (respaldo.exists() && !respaldo.delete()) {
            temporal.delete();
            throw new EdtException("No se pudo reemplazar el respaldo " + respaldo.getName());
        }
        if (!temporal.renameTo(respaldo)) {
            throw new EdtException("No se pudo crear el respaldo " + respaldo.getName());
        }
    }

    public static DocumentoEdt leer(File respaldo) throws EdtException {
        if (respaldo == null || !respaldo.isFile()) {
            throw new ArchivoNoEncontradoException("No existe el respaldo.");
        }
        if (respaldo.length() > ConstantesEdt.MAX_ARCHIVO) {
            throw new CampoInvalidoException("El respaldo es demasiado grande.");
        }
        byte[] bytes = null;
        try (FileInputStream entrada = new FileInputStream(respaldo)) {
            bytes = entrada.readAllBytes();
        } catch (IOException e) {
            throw new EdtException("No se pudo leer el respaldo: " + e.getMessage(), e);
        }
        return EdtReader.deBytes(bytes);
    }

    public static boolean hayRespaldoReciente(File documento) {
        File respaldo = archivoPara(documento);
        if (!respaldo.isFile()) {
            return false;
        }
        if (documento == null || !documento.isFile()) {
            return true;
        }
        return respaldo.lastModified() > documento.lastModified();
    }

    public static boolean borrar(File respaldo) {
        if (respaldo != null && respaldo.isFile()) {
            return respaldo.delete();
        }
        return false;
    }
}
