package ui;

import io.EdtException;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.swing.JOptionPane;
import javax.swing.Timer;
import model.DocumentoEdt;

public class Autoguardado implements ActionListener {

    public static final int SEGUNDOS_POR_DEFECTO = 30;

    private VentanaPrincipal ventana;
    private int segundosEntreRespaldos;
    private int segundosSinGuardar;
    private Timer reloj;
    private boolean primeraRevision;
    private File archivoRevisado;
    private File ultimoRespaldo;
    private boolean preguntando;

    public Autoguardado(VentanaPrincipal ventana) {
        this(ventana, SEGUNDOS_POR_DEFECTO);
    }

    public Autoguardado(VentanaPrincipal ventana, int segundos) {
        this.ventana = ventana;
        this.segundosEntreRespaldos = segundos;
        this.segundosSinGuardar = 0;
        this.primeraRevision = true;
        this.archivoRevisado = null;
        this.ultimoRespaldo = null;
        this.preguntando = false;
        this.reloj = new Timer(1000, this);
    }

    public void iniciar() {
        reloj.start();
    }

    public void detener() {
        reloj.stop();
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (preguntando) {
            return;
        }
        File actual = ventana.getArchivoActual();
        if (primeraRevision || cambioElArchivo(actual)) {
            primeraRevision = false;
            archivoRevisado = actual;
            segundosSinGuardar = 0;
            ofrecerRecuperacion(actual);
            return;
        }
        if (ventana.haySinGuardar()) {
            segundosSinGuardar++;
            if (segundosSinGuardar >= segundosEntreRespaldos) {
                segundosSinGuardar = 0;
                guardarRespaldo(actual);
            }
        } else {
            segundosSinGuardar = 0;
            if (ultimoRespaldo != null) {
                Respaldo.borrar(ultimoRespaldo);
                ultimoRespaldo = null;
            }
        }
    }

    private boolean cambioElArchivo(File actual) {
        if (actual == null && archivoRevisado == null) {
            return false;
        }
        if (actual == null || archivoRevisado == null) {
            return true;
        }
        return !actual.equals(archivoRevisado);
    }

    private void guardarRespaldo(File actual) {
        File respaldo = Respaldo.archivoPara(actual);
        try {
            DocumentoEdt doc = ventana.getDocumentoActual();
            doc.setFechaModificacion(System.currentTimeMillis());
            Respaldo.guardar(doc, respaldo);
            ultimoRespaldo = respaldo;
        } catch (EdtException ex) {
            System.err.println("Autoguardado: " + ex.getMessage());
        }
    }

    private void ofrecerRecuperacion(File actual) {
        File respaldo = Respaldo.archivoPara(actual);
        if (!respaldo.isFile()) {
            return;
        }
        if (!Respaldo.hayRespaldoReciente(actual)) {
            Respaldo.borrar(respaldo);
            return;
        }
        String nombre = Respaldo.SIN_TITULO;
        if (actual != null) {
            nombre = actual.getName();
        }
        String fecha = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss").format(new Date(respaldo.lastModified()));
        preguntando = true;
        int respuesta = JOptionPane.NO_OPTION;
        try {
            respuesta = JOptionPane.showConfirmDialog(ventana,
                    "Se encontró un autoguardado de \"" + nombre + "\" del " + fecha + ".\n"
                    + "Parece que el editor se cerró sin guardar los últimos cambios.\n"
                    + "¿Deseas recuperarlo?",
                    "Recuperar autoguardado", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        } finally {
            preguntando = false;
        }
        if (respuesta != JOptionPane.YES_OPTION) {
            Respaldo.borrar(respaldo);
            return;
        }
        try {
            DocumentoEdt recuperado = Respaldo.leer(respaldo);
            ventana.cargarRespaldo(recuperado);
            ultimoRespaldo = respaldo;
        } catch (EdtException ex) {
            JOptionPane.showMessageDialog(ventana, "No se pudo recuperar el autoguardado:\n" + ex.getMessage(),
                    "Autoguardado dañado", JOptionPane.ERROR_MESSAGE);
            Respaldo.borrar(respaldo);
        }
    }
}
