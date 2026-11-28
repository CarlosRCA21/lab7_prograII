package ui;

import io.ConstantesEdt;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;

public class MapaBytes {

    public static final int CABECERA = -1;
    public static final int INDICE = -2;
    public static final int CRC = -3;

    private byte[] datos;
    private List<Region> regiones;
    private List<String> problemas;
    private boolean esEdt;
    private boolean crcCorrecto;
    private boolean tieneCrc;
    private int numSecciones;
    private boolean comprimido;

    public MapaBytes(byte[] datos) {
        this.datos = datos;
        this.regiones = new ArrayList<Region>();
        this.problemas = new ArrayList<String>();
        this.esEdt = false;
        this.crcCorrecto = false;
        this.tieneCrc = false;
        this.numSecciones = 0;
        this.comprimido = false;
        analizar();
    }

    private void analizar() {
        int largo = datos.length;
        regiones.add(new Region("Cabecera", CABECERA, 0, Math.min(ConstantesEdt.TAM_CABECERA, largo), 0));
        if (largo < ConstantesEdt.TAM_CABECERA) {
            problemas.add("El archivo mide " + largo + " bytes: no alcanza ni para la cabecera (25 bytes).");
            return;
        }
        ByteBuffer bb = ByteBuffer.wrap(datos);
        esEdt = true;
        for (int i = 0; i < 4; i++) {
            if (datos[i] != ConstantesEdt.MAGIC[i]) {
                esEdt = false;
            }
        }
        if (!esEdt) {
            problemas.add("Los primeros 4 bytes no son 45 44 54 00: no es un archivo EDT.");
        }
        comprimido = (datos[6] & ConstantesEdt.BANDERA_COMPRIMIDO) != 0;
        numSecciones = bb.getShort(23);
        if (numSecciones < 1 || numSecciones > ConstantesEdt.MAX_SECCIONES) {
            problemas.add("Número de secciones fuera de 1..16: " + numSecciones);
            return;
        }
        int finIndice = ConstantesEdt.TAM_CABECERA + ConstantesEdt.TAM_ENTRADA_INDICE * numSecciones;
        regiones.add(new Region("Índice (" + numSecciones + " secciones)", INDICE,
                ConstantesEdt.TAM_CABECERA, Math.min(finIndice, largo), 0));
        if (finIndice > largo) {
            problemas.add("El índice termina en el byte " + finIndice + " pero el archivo mide " + largo + ".");
            return;
        }
        long finDatos = largo - ConstantesEdt.TAM_CRC;
        for (int i = 0; i < numSecciones; i++) {
            int pos = ConstantesEdt.TAM_CABECERA + ConstantesEdt.TAM_ENTRADA_INDICE * i;
            int tipo = datos[pos] & 0xFF;
            long offset = bb.getLong(pos + 1);
            int almacenada = bb.getInt(pos + 9);
            int original = bb.getInt(pos + 13);
            if (offset < finIndice || offset > largo || almacenada < 0) {
                problemas.add("La sección " + nombreSeccion(tipo) + " tiene un offset o tamaño imposible.");
            } else {
                long fin = offset + almacenada;
                if (fin > finDatos) {
                    problemas.add("La sección " + nombreSeccion(tipo) + " se sale del archivo (archivo incompleto).");
                    fin = Math.min(fin, largo);
                }
                regiones.add(new Region(nombreSeccion(tipo), tipo, (int) offset, (int) fin, original));
            }
        }
        if (largo >= finIndice + ConstantesEdt.TAM_CRC) {
            regiones.add(new Region("CRC32", CRC, largo - ConstantesEdt.TAM_CRC, largo, 0));
            tieneCrc = true;
            CRC32 crc = new CRC32();
            crc.update(datos, ConstantesEdt.TAM_CABECERA, largo - ConstantesEdt.TAM_CRC - ConstantesEdt.TAM_CABECERA);
            crcCorrecto = (int) crc.getValue() == bb.getInt(largo - ConstantesEdt.TAM_CRC);
            if (!crcCorrecto) {
                problemas.add("El CRC32 guardado no coincide con el calculado: el archivo fue modificado o está dañado.");
            }
        }
    }

    public static String nombreSeccion(int tipo) {
        String nombre = "Desconocida (" + tipo + ")";
        if (tipo == ConstantesEdt.SEC_META) {
            nombre = "Metadatos";
        } else if (tipo == ConstantesEdt.SEC_TEXTO) {
            nombre = "Texto";
        } else if (tipo == ConstantesEdt.SEC_ESTILOS) {
            nombre = "Estilos";
        } else if (tipo == ConstantesEdt.SEC_PARRAFOS) {
            nombre = "Párrafos";
        } else if (tipo == ConstantesEdt.SEC_TABLAS) {
            nombre = "Tablas";
        } else if (tipo == ConstantesEdt.SEC_IMAGENES) {
            nombre = "Imágenes";
        }
        return nombre;
    }

    public Region regionDe(int posicion) {
        Region encontrada = null;
        for (int i = 0; i < regiones.size(); i++) {
            Region r = regiones.get(i);
            if (posicion >= r.getInicio() && posicion < r.getFin()) {
                encontrada = r;
            }
        }
        return encontrada;
    }

    public byte[] getDatos() {
        return datos;
    }

    public List<Region> getRegiones() {
        return regiones;
    }

    public List<String> getProblemas() {
        return problemas;
    }

    public boolean esEdt() {
        return esEdt;
    }

    public boolean isCrcCorrecto() {
        return crcCorrecto;
    }

    public boolean tieneCrc() {
        return tieneCrc;
    }

    public boolean isComprimido() {
        return comprimido;
    }

    public int getNumSecciones() {
        return numSecciones;
    }

    public String tablaDeOffsets() {
        StringBuilder sb = new StringBuilder();
        sb.append("| Offset | Bytes | Contenido |\n");
        sb.append("|---|---|---|\n");
        for (int i = 0; i < regiones.size(); i++) {
            Region r = regiones.get(i);
            sb.append("| ").append(r.getInicio()).append(" – ").append(r.getFin() - 1).append(" | ")
                    .append(r.getTamano()).append(" | ").append(r.getNombre());
            if (r.getTipo() > 0 && r.getOriginal() != r.getTamano()) {
                sb.append(" (original: ").append(r.getOriginal()).append(" B)");
            }
            sb.append(" |\n");
        }
        return sb.toString();
    }

    public static class Region {

        private String nombre;
        private int tipo;
        private int inicio;
        private int fin;
        private int original;

        public Region(String nombre, int tipo, int inicio, int fin, int original) {
            this.nombre = nombre;
            this.tipo = tipo;
            this.inicio = inicio;
            this.fin = fin;
            this.original = original;
        }

        public String getNombre() {
            return nombre;
        }

        public int getTipo() {
            return tipo;
        }

        public int getInicio() {
            return inicio;
        }

        public int getFin() {
            return fin;
        }

        public int getTamano() {
            return fin - inicio;
        }

        public int getOriginal() {
            return original;
        }
    }
}
