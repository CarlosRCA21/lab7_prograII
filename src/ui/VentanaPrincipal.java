package ui;

import io.ArchivoCorruptoException;
import io.EdtException;
import io.EdtReader;
import io.EdtWriter;
import model.DocumentoEdt;

import java.awt.BorderLayout;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.StyledDocument;

public class VentanaPrincipal extends JFrame {

    private JTextPane panel = new JTextPane();
    private BarraHerramientas barra = new BarraHerramientas(panel);
    private JLabel etiquetaEstado = new JLabel();

    private File archivoActual = null;
    private boolean modificado = false;
    private long fechaCreacion = 0;
    private String autor = System.getProperty("user.name", "");
    private String titulo = "";
    private Autoguardado autoguardado;

    private DocumentListener oyente = new DocumentListener() {
        public void insertUpdate(DocumentEvent e) {
            marcarModificado();
        }

        public void removeUpdate(DocumentEvent e) {
            marcarModificado();
        }

        public void changedUpdate(DocumentEvent e) {
            marcarModificado();
        }
    };

    public VentanaPrincipal() {
        setSize(900, 600);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                salir();
            }
        });

        setJMenuBar(crearMenu());
        add(barra, BorderLayout.NORTH);
        add(new JScrollPane(panel), BorderLayout.CENTER);
        etiquetaEstado.setBorder(new EmptyBorder(3, 8, 3, 8));
        add(etiquetaEstado, BorderLayout.SOUTH);

        panel.addCaretListener(e -> barra.actualizarDesdeCursor());
        instalarDocumento(AdaptadorDocumento.nuevoDocumento());
        actualizarEstado();
        autoguardado = new Autoguardado(this);
        autoguardado.iniciar();
    }

    private JMenuBar crearMenu() {
        JMenuBar menuBar = new JMenuBar();

        JMenu menuArchivo = new JMenu("Archivo");
        menuArchivo.add(crearItem("Nuevo", KeyEvent.VK_N, false, e -> nuevo()));
        menuArchivo.add(crearItem("Abrir...", KeyEvent.VK_O, false, e -> abrir()));
        menuArchivo.add(crearItem("Guardar", KeyEvent.VK_S, false, e -> guardar()));
        menuArchivo.add(crearItem("Guardar como...", KeyEvent.VK_S, true, e -> guardarComo()));
        menuArchivo.addSeparator();
        menuArchivo.add(crearItem("Salir", 0, false, e -> salir()));
        menuBar.add(menuArchivo);

        JMenu menuHerramientas = new JMenu("Herramientas");
        menuHerramientas.add(crearItem("Ver estructura (hex)", 0, false, e -> verEstructura()));
        menuBar.add(menuHerramientas);

        return menuBar;
    }

    private JMenuItem crearItem(String texto, int tecla, boolean conShift, ActionListener accion) {
        JMenuItem item = new JMenuItem(texto);
        if (tecla != 0) {
            int mascara = InputEvent.CTRL_DOWN_MASK;
            if (conShift) {
                mascara = mascara | InputEvent.SHIFT_DOWN_MASK;
            }
            item.setAccelerator(KeyStroke.getKeyStroke(tecla, mascara));
        }
        item.addActionListener(accion);
        return item;
    }

    private void nuevo() {
        if (!confirmarCambios()) {
            return;
        }
        instalarDocumento(AdaptadorDocumento.nuevoDocumento());
        archivoActual = null;
        fechaCreacion = 0;
        autor = System.getProperty("user.name", "");
        titulo = "";
        modificado = false;
        actualizarEstado();
    }

    private void abrir() {

        if (!confirmarCambios()) {
            return;
        }
        JFileChooser selector = new JFileChooser();
        selector.setFileFilter(new FileNameExtensionFilter("Documentos EDT (*.edt)", "edt"));
        if (selector.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File archivo = selector.getSelectedFile();

        try {
            DocumentoEdt modelo = EdtReader.leer(archivo.toPath());
            instalarDocumento(AdaptadorDocumento.aDocumento(modelo));
            archivoActual = archivo;
            fechaCreacion = modelo.getFechaCreacion();
            autor = modelo.getAutor();
            titulo = modelo.getTitulo();
            modificado = false;
            actualizarEstado();
        } catch (ArchivoCorruptoException ex) {
            int r = JOptionPane.showConfirmDialog(this,
                    ex.getMessage() + "\n¿Desea cargar solo el texto?", "Archivo dañado",
                    JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (r == JOptionPane.YES_OPTION) {
                try {
                    DocumentoEdt parcial = new DocumentoEdt();
                    parcial.setTexto(EdtReader.leerSoloTexto(archivo.toPath()));
                    instalarDocumento(AdaptadorDocumento.aDocumento(parcial));
                    archivoActual = null;
                    fechaCreacion = 0;
                    titulo = "";
                    modificado = true;
                    actualizarEstado();
                } catch (EdtException e2) {
                    JOptionPane.showMessageDialog(this, e2.getMessage(),
                            "No se pudo recuperar", JOptionPane.ERROR_MESSAGE);
                }
            }

        } catch (EdtException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "No se pudo abrir el archivo", JOptionPane.ERROR_MESSAGE);
        }
    }

    private boolean guardar() {
        if (archivoActual == null) {
            return guardarComo();
        }
        return guardarEn(archivoActual);
    }

    private boolean guardarComo() {
        JFileChooser selector = new JFileChooser();
        selector.setFileFilter(new FileNameExtensionFilter("Documentos EDT (*.edt)", "edt"));
        if (selector.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return false;
        }
        File archivo = selector.getSelectedFile();
        if (!archivo.getName().toLowerCase().endsWith(".edt")) {
            archivo = new File(archivo.getParentFile(), archivo.getName() + ".edt");
        }
        if (archivo.exists()) {
            int respuesta = JOptionPane.showConfirmDialog(this,
                    "El archivo ya existe. Desea reemplazarlo?", "Guardar como",
                    JOptionPane.YES_NO_OPTION);
            if (respuesta != JOptionPane.YES_OPTION) {
                return false;
            }
        }
        return guardarEn(archivo);
    }

    private boolean guardarEn(File archivo) {
        if (titulo.isEmpty()) {
            titulo = archivo.getName().replaceFirst("\\.edt$", "");
        }
        DocumentoEdt modelo = getDocumentoActual();
        long ahora = System.currentTimeMillis();
        if (fechaCreacion == 0) {
            fechaCreacion = ahora;
        }
        modelo.setFechaCreacion(fechaCreacion);
        modelo.setFechaModificacion(ahora);
        try {
            EdtWriter.escribir(modelo, archivo.toPath());
            archivoActual = archivo;
            modificado = false;
            actualizarEstado();
            return true;
        } catch (EdtException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "No se pudo guardar", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    private void salir() {
        if (confirmarCambios()) {
            dispose();
            System.exit(0);
        }
    }

    private void verEstructura() {
        if (archivoActual == null) {
            JOptionPane.showMessageDialog(this, "Primero guarda el documento como .edt");
        } else {
            new VisorHex(this, archivoActual).setVisible(true);
        }
    }

    private boolean confirmarCambios() {
        if (!modificado) {
            return true;
        }
        int respuesta = JOptionPane.showConfirmDialog(this,
                "Hay cambios sin guardar. Desea guardarlos?", "Cambios sin guardar",
                JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (respuesta == JOptionPane.YES_OPTION) {
            return guardar();
        }
        return respuesta == JOptionPane.NO_OPTION;
    }

    private void instalarDocumento(final StyledDocument doc) {
        panel.setDocument(doc);
        SwingUtilities.invokeLater(new Runnable() {
            public void run() {
                doc.addDocumentListener(oyente);
            }
        });
        barra.actualizarDesdeCursor();
    }

    private void marcarModificado() {
        if (!modificado) {
            modificado = true;
            actualizarEstado();
        }
    }

    private void actualizarEstado() {
        String nombre = "Sin titulo";
        if (archivoActual != null) {
            nombre = archivoActual.getName();
        }
        if (modificado) {
            nombre = nombre + " *";
        }
        etiquetaEstado.setText(nombre);
        setTitle(nombre + " - Editor EDT");
    }

    public DocumentoEdt getDocumentoActual() {
        String tituloDocumento = titulo;
        if (tituloDocumento.isEmpty() && archivoActual != null) {
            tituloDocumento = archivoActual.getName().replaceFirst("\\.edt$", "");
        }
        DocumentoEdt modelo = AdaptadorDocumento.aModelo(panel.getStyledDocument(), autor, tituloDocumento);
        modelo.setFechaCreacion(fechaCreacion);
        return modelo;
    }

    public void cargarRespaldo(DocumentoEdt doc) {
        instalarDocumento(AdaptadorDocumento.aDocumento(doc));
        fechaCreacion = doc.getFechaCreacion();
        autor = doc.getAutor();
        titulo = doc.getTitulo();
        modificado = true;
        actualizarEstado();
    }

    public File getArchivoActual() {
        return archivoActual;
    }

    public boolean haySinGuardar() {
        return modificado;
    }
}
