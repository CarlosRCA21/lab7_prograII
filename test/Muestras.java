import io.ConstantesEdt;
import io.EdtException;
import io.EdtWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;
import model.DocumentoEdt;
import model.Parrafo;
import model.Run;

public class Muestras {

    public static final long FECHA_CREACION = 1764316800000L;
    public static final long FECHA_MODIFICACION = 1764320400000L;
    public static final String CARPETA = "muestras";
    public static final String CARPETA_DANADOS = CARPETA + File.separator + "dañados";

    public static DocumentoEdt ejemplo1() {
        String texto = "Editor EDT\nEste documento tiene negrita, cursiva, subrayado y tachado.\nTexto en rojo, Arial 16.";
        DocumentoEdt doc = new DocumentoEdt();
        doc.setAutor("Equipo Lab7");
        doc.setTitulo("Ejemplo 1");
        doc.setTexto(texto);
        doc.setFechaCreacion(FECHA_CREACION);
        doc.setFechaModificacion(FECHA_MODIFICACION);
        List<Run> runs = new ArrayList<Run>();
        int salto1 = texto.indexOf('\n');
        int salto2 = texto.indexOf('\n', salto1 + 1);
        runs.add(new Run(0, salto1, "Serif", 24, Run.NEGRITA, 0, 0, 128));
        runs.add(new Run(salto1, salto2 - salto1, "SansSerif", 14, 0, 0, 0, 0));
        runs.add(new Run(salto2, texto.length() - salto2, "Arial", 16, Run.NEGRITA | Run.CURSIVA, 200, 0, 0));
        doc.setRuns(runs);
        List<Parrafo> parrafos = new ArrayList<Parrafo>();
        parrafos.add(new Parrafo(0, Parrafo.CENTRO, 0f, Parrafo.SIN_LISTA));
        parrafos.add(new Parrafo(salto1 + 1, Parrafo.IZQUIERDA, 0f, Parrafo.SIN_LISTA));
        parrafos.add(new Parrafo(salto2 + 1, Parrafo.DERECHA, 0.5f, Parrafo.SIN_LISTA));
        doc.setParrafos(parrafos);
        return doc;
    }

    public static DocumentoEdt ejemplo2() {
        StringBuilder sb = new StringBuilder();
        sb.append("Canción de cuna: el niño, la señora y el pingüino comieron ñame. 😀👍🏽 漢字\n");
        for (int i = 1; i <= 40; i++) {
            sb.append("Línea ").append(i).append(": el formato binario .edt guarda texto, estilos y párrafos.\n");
        }
        String texto = sb.toString();
        DocumentoEdt doc = new DocumentoEdt();
        doc.setAutor("Equipo Lab7 – Persona C");
        doc.setTitulo("Ejemplo 2: tildes, ñ y emojis");
        doc.setTexto(texto);
        doc.setFechaCreacion(FECHA_CREACION);
        doc.setFechaModificacion(FECHA_MODIFICACION);
        int emoji = texto.indexOf("😀");
        List<Run> runs = new ArrayList<Run>();
        runs.add(new Run(0, emoji, "Georgia", 18, Run.SUBRAYADO, 0, 100, 0));
        runs.add(new Run(emoji, 2, "Segoe UI Emoji", 20, 0, 0, 0, 0));
        runs.add(new Run(emoji + 2, texto.length() - emoji - 2, "Monospaced", 12, Run.TACHADO, 90, 90, 90));
        doc.setRuns(runs);
        List<Parrafo> parrafos = new ArrayList<Parrafo>();
        int inicio = 0;
        while (inicio < texto.length()) {
            parrafos.add(new Parrafo(inicio, Parrafo.JUSTIFICADO, 0f, Parrafo.SIN_LISTA));
            inicio = texto.indexOf('\n', inicio) + 1;
        }
        parrafos.add(new Parrafo(texto.length(), Parrafo.IZQUIERDA, 0f, Parrafo.SIN_LISTA));
        doc.setParrafos(parrafos);
        return doc;
    }

    public static int offsetDeSeccion(byte[] datos, int tipo) {
        ByteBuffer bb = ByteBuffer.wrap(datos);
        int n = bb.getShort(23);
        for (int i = 0; i < n; i++) {
            int pos = ConstantesEdt.TAM_CABECERA + ConstantesEdt.TAM_ENTRADA_INDICE * i;
            if ((datos[pos] & 0xFF) == tipo) {
                return (int) bb.getLong(pos + 1);
            }
        }
        return -1;
    }

    public static void corregirCrc(byte[] datos) {
        CRC32 crc = new CRC32();
        crc.update(datos, ConstantesEdt.TAM_CABECERA, datos.length - ConstantesEdt.TAM_CRC - ConstantesEdt.TAM_CABECERA);
        ByteBuffer.wrap(datos).putInt(datos.length - ConstantesEdt.TAM_CRC, (int) crc.getValue());
    }

    public static byte[] truncado(byte[] original) {
        byte[] mitad = new byte[original.length / 2];
        System.arraycopy(original, 0, mitad, 0, mitad.length);
        return mitad;
    }

    public static byte[] byteAlterado(byte[] original) {
        byte[] copia = original.clone();
        int texto = offsetDeSeccion(copia, ConstantesEdt.SEC_TEXTO);
        int posicion = texto + 4 + 2;
        copia[posicion] = (byte) (copia[posicion] ^ 0x20);
        return copia;
    }

    public static byte[] magicFalso(byte[] original) {
        byte[] copia = original.clone();
        copia[0] = 'P';
        copia[1] = 'D';
        copia[2] = 'F';
        copia[3] = '!';
        return copia;
    }

    public static byte[] versionFutura(byte[] original) {
        byte[] copia = original.clone();
        ByteBuffer.wrap(copia).putShort(4, (short) 9);
        return copia;
    }

    public static byte[] runsAbsurdos(byte[] original) {
        byte[] copia = original.clone();
        int estilos = offsetDeSeccion(copia, ConstantesEdt.SEC_ESTILOS);
        ByteBuffer.wrap(copia).putInt(estilos, 2000000000);
        corregirCrc(copia);
        return copia;
    }

    public static void escribir(File archivo, byte[] datos) throws IOException {
        archivo.getParentFile().mkdirs();
        try (FileOutputStream salida = new FileOutputStream(archivo)) {
            salida.write(datos);
        }
    }

    public static void main(String[] args) throws EdtException, IOException {
        byte[] uno = EdtWriter.aBytes(ejemplo1());
        byte[] dos = EdtWriter.aBytes(ejemplo2(), true);
        byte[] dosSinComprimir = EdtWriter.aBytes(ejemplo2());
        escribir(new File(CARPETA, "ejemplo1.edt"), uno);
        escribir(new File(CARPETA, "ejemplo2.edt"), dos);
        escribir(new File(CARPETA_DANADOS, "truncado.edt"), truncado(uno));
        escribir(new File(CARPETA_DANADOS, "byte_alterado.edt"), byteAlterado(uno));
        escribir(new File(CARPETA_DANADOS, "extension_cambiada.txt"), uno);
        escribir(new File(CARPETA_DANADOS, "magic_falso.edt"), magicFalso(uno));
        escribir(new File(CARPETA_DANADOS, "version_futura.edt"), versionFutura(uno));
        escribir(new File(CARPETA_DANADOS, "runs_absurdos.edt"), runsAbsurdos(uno));
        System.out.println("ejemplo1.edt: " + uno.length + " bytes");
        System.out.println("ejemplo2.edt: " + dos.length + " bytes comprimido (" + dosSinComprimir.length + " sin comprimir)");
        System.out.println("Muestras y archivos dañados creados en " + new File(CARPETA).getAbsolutePath());
    }
}
