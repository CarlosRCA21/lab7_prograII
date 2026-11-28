/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package editor.io;

public final class ConstantesEdt {

    private ConstantesEdt() {
    }

    public static final byte[] MAGIC = {0x45, 0x44, 0x54, 0x00};
    public static final short VERSION = 1;
    public static final String EXTENSION = ".edt";

    public static final int TAM_CABECERA = 25;
    public static final int TAM_ENTRADA_INDICE = 17;
    public static final int TAM_CRC = 4;
    public static final int MAX_SECCIONES = 16;
    public static final int MAX_LONG_ORIGINAL = 64 * 1024 * 1024;
    public static final long MAX_ARCHIVO = 256L * 1024 * 1024;

    public static final byte BANDERA_COMPRIMIDO = 1, BANDERA_CIFRADO = 2;

    public static final int SEC_META = 1, SEC_TEXTO = 2, SEC_ESTILOS = 3,
            SEC_PARRAFOS = 4, SEC_TABLAS = 5, SEC_IMAGENES = 6;

    public static final int ESTILO_NEGRITA = 1, ESTILO_CURSIVA = 2, ESTILO_SUBRAYADO = 4,
            ESTILO_TACHADO = 8, ESTILOS_VALIDOS = 0x0F;

    public static final int MIN_FUENTE = 6, MAX_FUENTE = 200;
    public static final int MAX_FILAS = 50, MAX_COLUMNAS = 20, MAX_ANCHO_COLUMNA = 5000;
    public static final float MAX_INTERLINEADO = 10f;

    public static final int MIN_BYTES_RUN = 21;
    public static final int MIN_BYTES_PARRAFO = 10;
    public static final int MIN_BYTES_TABLA = 22;
    public static final int MIN_BYTES_CELDA = 12;

    public static final char MARCADOR_TABLA = '\uFFFC';
}
