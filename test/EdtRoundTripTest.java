import io.EdtException;
import io.EdtReader;
import io.EdtWriter;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import model.DocumentoEdt;
import model.Parrafo;
import model.Run;
import org.junit.Test;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EdtRoundTripTest {

    private DocumentoEdt idaYVuelta(DocumentoEdt original) throws EdtException {
        byte[] bytes = EdtWriter.aBytes(original);
        return EdtReader.deBytes(bytes);
    }

    private void compararSinFechaModificacion(byte[] a, byte[] b) {
        assertEquals("Los dos archivos deben medir lo mismo", a.length, b.length);
        for (int i = 0; i < a.length; i++) {
            if (i < 15 || i > 22) {
                assertEquals("Byte distinto en la posición " + i, a[i], b[i]);
            }
        }
    }

    @Test
    public void documentoConEstilosVuelveIgual() throws EdtException {
        DocumentoEdt original = Muestras.ejemplo1();
        DocumentoEdt leido = idaYVuelta(original);
        assertTrue(original.mismoContenido(leido));
        assertEquals(original.getFechaModificacion(), leido.getFechaModificacion());
        assertEquals(3, leido.getRuns().size());
        assertEquals("Arial", leido.getRuns().get(2).getFuente());
        assertEquals(200, leido.getRuns().get(2).getRojo());
        assertEquals(Parrafo.CENTRO, leido.getParrafos().get(0).getAlineacion());
    }

    @Test
    public void guardarAbrirGuardarDaLosMismosBytesMenosLaFecha() throws EdtException {
        DocumentoEdt original = Muestras.ejemplo1();
        byte[] primero = EdtWriter.aBytes(original);
        DocumentoEdt abierto = EdtReader.deBytes(primero);
        abierto.setFechaModificacion(original.getFechaModificacion() + 60000);
        byte[] segundo = EdtWriter.aBytes(abierto);
        compararSinFechaModificacion(primero, segundo);
        boolean fechaCambio = false;
        for (int i = 15; i <= 22; i++) {
            if (primero[i] != segundo[i]) {
                fechaCambio = true;
            }
        }
        assertTrue("La fecha de modificación sí debe cambiar", fechaCambio);
    }

    @Test
    public void idaYVueltaEnDiscoConservaFechaDeCreacion() throws EdtException, IOException {
        Path carpeta = Files.createTempDirectory("edt");
        Path ruta = carpeta.resolve("prueba.edt");
        DocumentoEdt original = Muestras.ejemplo1();
        EdtWriter.escribir(original, ruta);
        byte[] primero = Files.readAllBytes(ruta);
        DocumentoEdt abierto = EdtReader.leer(ruta);
        assertEquals(Muestras.FECHA_CREACION, abierto.getFechaCreacion());
        EdtWriter.escribir(abierto, ruta);
        byte[] segundo = Files.readAllBytes(ruta);
        compararSinFechaModificacion(primero, segundo);
        assertTrue(original.mismoContenido(EdtReader.leer(ruta)));
    }

    @Test
    public void documentoVacio() throws EdtException {
        DocumentoEdt vacio = new DocumentoEdt();
        DocumentoEdt leido = idaYVuelta(vacio);
        assertEquals("", leido.getTexto());
        assertEquals(0, leido.getRuns().size());
        assertEquals(0, leido.getParrafos().size());
        assertTrue(vacio.mismoContenido(leido));
    }

    @Test
    public void documentoVacioConUnParrafo() throws EdtException {
        DocumentoEdt vacio = new DocumentoEdt();
        List<Parrafo> parrafos = new ArrayList<Parrafo>();
        parrafos.add(new Parrafo(0, Parrafo.IZQUIERDA, 0f, Parrafo.SIN_LISTA));
        vacio.setParrafos(parrafos);
        assertTrue(vacio.mismoContenido(idaYVuelta(vacio)));
    }

    @Test
    public void caracteresEspecialesTildesEnesYEmojis() throws EdtException {
        DocumentoEdt original = Muestras.ejemplo2();
        DocumentoEdt leido = idaYVuelta(original);
        assertTrue(original.mismoContenido(leido));
        assertTrue(leido.getTexto().contains("Canción"));
        assertTrue(leido.getTexto().contains("ñame"));
        assertTrue(leido.getTexto().contains("😀👍🏽"));
        assertTrue(leido.getTexto().contains("漢字"));
        Run emoji = leido.getRuns().get(1);
        assertEquals("😀", leido.getTexto().substring(emoji.getInicio(), emoji.getInicio() + emoji.getLongitud()));
    }

    @Test
    public void autorYTituloConCaracteresEspeciales() throws EdtException {
        DocumentoEdt doc = new DocumentoEdt();
        doc.setAutor("Ñandú Pérez 🚀");
        doc.setTitulo("Título «especial»");
        doc.setTexto("hola");
        DocumentoEdt leido = idaYVuelta(doc);
        assertEquals("Ñandú Pérez 🚀", leido.getAutor());
        assertEquals("Título «especial»", leido.getTitulo());
    }

    @Test
    public void lasDieciseisCombinacionesDeEstilo() throws EdtException {
        DocumentoEdt doc = new DocumentoEdt();
        doc.setTexto("ABCDEFGHIJKLMNOP");
        List<Run> runs = new ArrayList<Run>();
        for (int banderas = 0; banderas < 16; banderas++) {
            runs.add(new Run(banderas, 1, "Dialog", 8 + banderas, banderas, banderas * 16, 255 - banderas, 7));
        }
        doc.setRuns(runs);
        DocumentoEdt leido = idaYVuelta(doc);
        assertEquals(16, leido.getRuns().size());
        for (int banderas = 0; banderas < 16; banderas++) {
            Run r = leido.getRuns().get(banderas);
            assertEquals(banderas, r.getBanderas());
            assertEquals((banderas & Run.NEGRITA) != 0, r.esNegrita());
            assertEquals((banderas & Run.CURSIVA) != 0, r.esCursiva());
            assertEquals((banderas & Run.SUBRAYADO) != 0, r.esSubrayado());
            assertEquals((banderas & Run.TACHADO) != 0, r.esTachado());
        }
        assertTrue(doc.mismoContenido(leido));
    }

    @Test
    public void coloresYTamanosEnLosLimites() throws EdtException {
        DocumentoEdt doc = new DocumentoEdt();
        doc.setTexto("ab");
        List<Run> runs = new ArrayList<Run>();
        runs.add(new Run(0, 1, "Serif", 6, 0, 0, 0, 0));
        runs.add(new Run(1, 1, "Serif", 200, 15, 255, 255, 255));
        doc.setRuns(runs);
        assertTrue(doc.mismoContenido(idaYVuelta(doc)));
    }

    @Test
    public void textoLargoConCompresion() throws EdtException {
        DocumentoEdt doc = Muestras.ejemplo2();
        byte[] normal = EdtWriter.aBytes(doc);
        byte[] comprimido = EdtWriter.aBytes(doc, true);
        assertTrue("El comprimido debe ser más pequeño", comprimido.length < normal.length);
        assertTrue(doc.mismoContenido(EdtReader.deBytes(comprimido)));
    }

    @Test
    public void lasMuestrasDelRepositorioSeLeenBien() throws EdtException, IOException {
        assertTrue(Muestras.ejemplo1().mismoContenido(EdtReader.leer(new File("muestras/ejemplo1.edt").toPath())));
        assertTrue(Muestras.ejemplo2().mismoContenido(EdtReader.leer(new File("muestras/ejemplo2.edt").toPath())));
        assertArrayEquals(EdtWriter.aBytes(Muestras.ejemplo1()), Files.readAllBytes(new File("muestras/ejemplo1.edt").toPath()));
    }

    @Test
    public void cabeceraTieneMagicVersionYNumeroDeSecciones() throws EdtException {
        byte[] bytes = EdtWriter.aBytes(Muestras.ejemplo1());
        assertEquals(0x45, bytes[0]);
        assertEquals(0x44, bytes[1]);
        assertEquals(0x54, bytes[2]);
        assertEquals(0x00, bytes[3]);
        assertEquals(1, ((bytes[4] & 0xFF) << 8) | (bytes[5] & 0xFF));
        assertEquals(0, bytes[6]);
        int secciones = ((bytes[23] & 0xFF) << 8) | (bytes[24] & 0xFF);
        assertEquals(5, secciones);
        assertEquals(110, Muestras.offsetDeSeccion(bytes, 1));
        assertFalse(Muestras.offsetDeSeccion(bytes, 2) < 110);
    }
}
