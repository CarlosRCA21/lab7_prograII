import io.EdtException;
import io.EdtWriter;
import java.util.List;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import ui.MapaBytes;

public class MapaBytesTest {

    @Test
    public void lasRegionesCubrenTodoElArchivoSinHuecos() throws EdtException {
        byte[] datos = EdtWriter.aBytes(Muestras.ejemplo1());
        MapaBytes mapa = new MapaBytes(datos);
        assertTrue(mapa.esEdt());
        assertTrue(mapa.isCrcCorrecto());
        assertTrue(mapa.getProblemas().isEmpty());
        List<MapaBytes.Region> regiones = mapa.getRegiones();
        assertEquals(8, regiones.size());
        int esperado = 0;
        for (int i = 0; i < regiones.size(); i++) {
            assertEquals(esperado, regiones.get(i).getInicio());
            esperado = regiones.get(i).getFin();
        }
        assertEquals(datos.length, esperado);
        assertEquals("Cabecera", regiones.get(0).getNombre());
        assertEquals(25, regiones.get(1).getInicio());
        assertEquals(110, regiones.get(2).getInicio());
        assertEquals("Metadatos", regiones.get(2).getNombre());
        assertEquals("CRC32", regiones.get(7).getNombre());
    }

    @Test
    public void detectaCompresionYLongitudOriginal() throws EdtException {
        MapaBytes mapa = new MapaBytes(EdtWriter.aBytes(Muestras.ejemplo2(), true));
        assertTrue(mapa.isComprimido());
        MapaBytes.Region texto = mapa.getRegiones().get(3);
        assertEquals("Texto", texto.getNombre());
        assertTrue(texto.getOriginal() > texto.getTamano());
    }

    @Test
    public void avisaCrcMaloYArchivoTruncado() throws EdtException {
        byte[] datos = EdtWriter.aBytes(Muestras.ejemplo1());
        MapaBytes alterado = new MapaBytes(Muestras.byteAlterado(datos));
        assertFalse(alterado.isCrcCorrecto());
        assertEquals(1, alterado.getProblemas().size());
        MapaBytes truncado = new MapaBytes(Muestras.truncado(datos));
        assertFalse(truncado.getProblemas().isEmpty());
        MapaBytes falso = new MapaBytes(Muestras.magicFalso(datos));
        assertFalse(falso.esEdt());
    }

    @Test
    public void nuncaFallaConBytesRaros() {
        Random azar = new Random(7);
        for (int i = 0; i < 500; i++) {
            byte[] basura = new byte[azar.nextInt(300)];
            azar.nextBytes(basura);
            MapaBytes mapa = new MapaBytes(basura);
            assertTrue(mapa.getRegiones().size() >= 1);
            for (int p = 0; p < basura.length; p++) {
                mapa.regionDe(p);
            }
            mapa.tablaDeOffsets();
        }
    }

    @Test
    public void tablaDeOffsetsTieneUnaFilaPorRegion() throws EdtException {
        MapaBytes mapa = new MapaBytes(EdtWriter.aBytes(Muestras.ejemplo1()));
        String tabla = mapa.tablaDeOffsets();
        assertTrue(tabla.contains("| 0 – 24 | 25 | Cabecera |"));
        assertTrue(tabla.contains("| 25 – 109 | 85 | Índice (5 secciones) |"));
        assertEquals(2 + mapa.getRegiones().size(), tabla.split("\n").length);
    }
}
