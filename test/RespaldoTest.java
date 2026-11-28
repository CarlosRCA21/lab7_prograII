import io.ArchivoNoEncontradoException;
import io.EdtException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import model.DocumentoEdt;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import ui.Respaldo;

public class RespaldoTest {

    @Test
    public void elRespaldoSeLlamaComoElArchivoMasBak() {
        File doc = new File("carpeta", "informe.edt");
        assertEquals(new File("carpeta", "informe.edt.bak"), Respaldo.archivoPara(doc));
        assertTrue(Respaldo.archivoPara(null).getName().equals("sin_titulo.edt.bak"));
    }

    @Test
    public void guardarYLeerElRespaldo() throws IOException, EdtException {
        File carpeta = Files.createTempDirectory("bak").toFile();
        File respaldo = Respaldo.archivoPara(new File(carpeta, "doc.edt"));
        DocumentoEdt original = Muestras.ejemplo2();
        Respaldo.guardar(original, respaldo);
        assertTrue(respaldo.isFile());
        assertFalse(new File(respaldo.getPath() + ".tmp").exists());
        assertTrue(original.mismoContenido(Respaldo.leer(respaldo)));
        DocumentoEdt otro = Muestras.ejemplo1();
        Respaldo.guardar(otro, respaldo);
        assertTrue(otro.mismoContenido(Respaldo.leer(respaldo)));
    }

    @Test
    public void respaldoMasNuevoQueElDocumento() throws IOException, EdtException {
        File carpeta = Files.createTempDirectory("bak").toFile();
        File doc = new File(carpeta, "doc.edt");
        assertFalse(Respaldo.hayRespaldoReciente(doc));
        Muestras.escribir(doc, new byte[]{1});
        doc.setLastModified(1000000000000L);
        File respaldo = Respaldo.archivoPara(doc);
        Respaldo.guardar(Muestras.ejemplo1(), respaldo);
        respaldo.setLastModified(1000000060000L);
        assertTrue(Respaldo.hayRespaldoReciente(doc));
        doc.setLastModified(1000000120000L);
        assertFalse(Respaldo.hayRespaldoReciente(doc));
        assertTrue(Respaldo.borrar(respaldo));
        assertFalse(respaldo.exists());
        assertFalse(Respaldo.borrar(respaldo));
    }

    @Test
    public void respaldoDeDocumentoSinGuardarNuncaVence() throws IOException, EdtException {
        File carpeta = Files.createTempDirectory("bak").toFile();
        File docInexistente = new File(carpeta, "nuevo.edt");
        Respaldo.guardar(Muestras.ejemplo1(), Respaldo.archivoPara(docInexistente));
        assertTrue(Respaldo.hayRespaldoReciente(docInexistente));
    }

    @Test
    public void respaldoDanadoLanzaEdtException() throws IOException {
        File carpeta = Files.createTempDirectory("bak").toFile();
        File respaldo = new File(carpeta, "malo.edt.bak");
        try (FileOutputStream salida = new FileOutputStream(respaldo)) {
            salida.write(new byte[]{0x45, 0x44, 0x54, 0x00, 0, 1});
        }
        try {
            Respaldo.leer(respaldo);
            fail("Debió lanzar EdtException");
        } catch (EdtException e) {
            assertTrue(e.getMessage().length() > 0);
        }
        try {
            Respaldo.leer(new File(carpeta, "no_existe.edt.bak"));
            fail("Debió lanzar ArchivoNoEncontradoException");
        } catch (ArchivoNoEncontradoException e) {
            assertTrue(true);
        } catch (EdtException e) {
            fail("Excepción equivocada: " + e);
        }
    }
}
