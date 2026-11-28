import io.ArchivoCorruptoException;
import io.ArchivoNoEncontradoException;
import io.ArchivoTruncadoException;
import io.CampoInvalidoException;
import io.EdtException;
import io.EdtReader;
import io.EdtWriter;
import io.ExtensionInvalidaException;
import io.FormatoInvalidoException;
import io.VersionNoSoportadaException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import model.DocumentoEdt;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class EdtErroresTest {

    private static final String DANADOS = "muestras/dañados/";

    private Path ruta(String nombre) {
        return new File(DANADOS + nombre).toPath();
    }

    @Test
    public void archivoQueNoExiste() {
        try {
            EdtReader.leer(new File("muestras/no_existe.edt").toPath());
            fail("Debió lanzar ArchivoNoEncontradoException");
        } catch (ArchivoNoEncontradoException e) {
            assertTrue(e.getMessage().length() > 0);
        } catch (EdtException e) {
            fail("Excepción equivocada: " + e);
        }
    }

    @Test
    public void extensionCambiada() {
        try {
            EdtReader.leer(ruta("extension_cambiada.txt"));
            fail("Debió lanzar ExtensionInvalidaException");
        } catch (ExtensionInvalidaException e) {
            assertTrue(e.getMessage().contains(".edt"));
        } catch (EdtException e) {
            fail("Excepción equivocada: " + e);
        }
    }

    @Test
    public void guardarConExtensionEquivocada() throws IOException {
        Path destino = Files.createTempDirectory("edt").resolve("documento.txt");
        try {
            EdtWriter.escribir(Muestras.ejemplo1(), destino);
            fail("Debió lanzar ExtensionInvalidaException");
        } catch (ExtensionInvalidaException e) {
            assertTrue(!Files.exists(destino));
        } catch (EdtException e) {
            fail("Excepción equivocada: " + e);
        }
    }

    @Test
    public void magicFalso() {
        try {
            EdtReader.leer(ruta("magic_falso.edt"));
            fail("Debió lanzar FormatoInvalidoException");
        } catch (FormatoInvalidoException e) {
            assertTrue(e.getMessage().contains("No es un archivo EDT"));
        } catch (EdtException e) {
            fail("Excepción equivocada: " + e);
        }
    }

    @Test
    public void versionNoSoportada() {
        try {
            EdtReader.leer(ruta("version_futura.edt"));
            fail("Debió lanzar VersionNoSoportadaException");
        } catch (VersionNoSoportadaException e) {
            assertEquals(9, e.getVersion());
            assertTrue(e.getMessage().contains("9"));
        } catch (EdtException e) {
            fail("Excepción equivocada: " + e);
        }
    }

    @Test
    public void archivoTruncadoALaMitad() {
        try {
            EdtReader.leer(ruta("truncado.edt"));
            fail("Debió lanzar ArchivoTruncadoException");
        } catch (ArchivoTruncadoException e) {
            assertTrue(e.getMessage().toLowerCase().contains("incompleto"));
        } catch (EdtException e) {
            fail("Excepción equivocada: " + e);
        }
    }

    @Test
    public void unByteAlteradoRompeElCrc() {
        try {
            EdtReader.leer(ruta("byte_alterado.edt"));
            fail("Debió lanzar ArchivoCorruptoException");
        } catch (ArchivoCorruptoException e) {
            assertTrue(e.getMessage().contains("CRC"));
        } catch (EdtException e) {
            fail("Excepción equivocada: " + e);
        }
    }

    @Test
    public void conCrcMaloSeRecuperaSoloElTexto() throws EdtException {
        String texto = EdtReader.leerSoloTexto(ruta("byte_alterado.edt"));
        String original = Muestras.ejemplo1().getTexto();
        assertEquals(original.length(), texto.length());
        assertNotEquals(original, texto);
        assertEquals(original.substring(5), texto.substring(5));
    }

    @Test
    public void runsAbsurdosSeRechazanSinReservarMemoria() {
        try {
            EdtReader.leer(ruta("runs_absurdos.edt"));
            fail("Debió lanzar CampoInvalidoException");
        } catch (CampoInvalidoException e) {
            assertTrue(e.getMessage().contains("runs"));
        } catch (EdtException e) {
            fail("Excepción equivocada: " + e);
        }
    }

    @Test
    public void numeroDeSeccionesFueraDeRango() throws EdtException {
        byte[] datos = EdtWriter.aBytes(Muestras.ejemplo1());
        datos[23] = 0x03;
        datos[24] = (byte) 0xE7;
        try {
            EdtReader.deBytes(datos);
            fail("Debió lanzar CampoInvalidoException");
        } catch (CampoInvalidoException e) {
            assertTrue(e.getMessage().contains("secciones"));
        }
    }

    @Test
    public void tamanoDeFuenteAbsurdo() throws EdtException {
        byte[] datos = EdtWriter.aBytes(Muestras.ejemplo1());
        int estilos = Muestras.offsetDeSeccion(datos, 3);
        int largoFuente = java.nio.ByteBuffer.wrap(datos).getInt(estilos + 12);
        int posTamano = estilos + 16 + largoFuente;
        datos[posTamano] = 0x01;
        datos[posTamano + 1] = (byte) 0xF4;
        Muestras.corregirCrc(datos);
        try {
            EdtReader.deBytes(datos);
            fail("Debió lanzar CampoInvalidoException");
        } catch (CampoInvalidoException e) {
            assertTrue(e.getMessage().contains("500"));
        }
    }

    @Test
    public void todasLasExcepcionesSonEdtException() {
        String[] archivos = {"truncado.edt", "byte_alterado.edt", "extension_cambiada.txt",
            "magic_falso.edt", "version_futura.edt", "runs_absurdos.edt"};
        for (int i = 0; i < archivos.length; i++) {
            try {
                EdtReader.leer(ruta(archivos[i]));
                fail("El archivo " + archivos[i] + " debió rechazarse");
            } catch (EdtException e) {
                assertTrue(e instanceof EdtException);
            }
        }
    }

    @Test
    public void reglaDeOroCortandoElArchivoEnCadaPosicion() throws EdtException {
        byte[] completo = EdtWriter.aBytes(Muestras.ejemplo1());
        for (int largo = 0; largo < completo.length; largo++) {
            byte[] cortado = new byte[largo];
            System.arraycopy(completo, 0, cortado, 0, largo);
            leerSinErroresDeJava(cortado, "cortado a " + largo + " bytes");
        }
    }

    @Test
    public void reglaDeOroCambiandoCadaByte() throws EdtException {
        byte[] completo = EdtWriter.aBytes(Muestras.ejemplo2(), true);
        for (int i = 0; i < completo.length; i++) {
            byte[] copia = completo.clone();
            copia[i] = (byte) (copia[i] ^ 0xFF);
            leerSinErroresDeJava(copia, "byte " + i + " invertido");
            Muestras.corregirCrc(copia);
            leerSinErroresDeJava(copia, "byte " + i + " invertido con CRC corregido");
        }
    }

    @Test
    public void reglaDeOroConBasuraAleatoria() {
        Random azar = new Random(2026);
        for (int i = 0; i < 300; i++) {
            byte[] basura = new byte[azar.nextInt(400)];
            azar.nextBytes(basura);
            if (basura.length > 4 && i % 2 == 0) {
                basura[0] = 0x45;
                basura[1] = 0x44;
                basura[2] = 0x54;
                basura[3] = 0x00;
                basura[4] = 0;
                if (basura.length > 5) {
                    basura[5] = 1;
                }
            }
            leerSinErroresDeJava(basura, "basura " + i);
        }
    }

    private void leerSinErroresDeJava(byte[] datos, String caso) {
        try {
            DocumentoEdt doc = EdtReader.deBytes(datos);
            assertTrue(doc != null);
        } catch (EdtException e) {
            assertTrue(e.getMessage() != null);
        } catch (Throwable t) {
            fail("Con " + caso + " el lector lanzó " + t + " en vez de una EdtException");
        }
    }
}
