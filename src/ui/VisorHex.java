package ui;

import io.ConstantesEdt;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

public class VisorHex extends JDialog implements ActionListener {

    private static final long serialVersionUID = 1L;

    private static final int BYTES_POR_LINEA = 16;
    private static final int MAXIMO_MOSTRADO = 256 * 1024;

    private JTextPane areaHex;
    private JLabel lblResumen;
    private JPanel panelLeyenda;
    private JTextArea areaProblemas;
    private JButton btnAbrir;
    private JButton btnCopiar;
    private List<JButton> botonesRegion;
    private List<Integer> inicioDeLinea;
    private MapaBytes mapa;
    private File archivo;

    public VisorHex(JFrame padre, File archivo) {
        super(padre, "Estructura del archivo EDT", false);
        this.botonesRegion = new ArrayList<JButton>();
        this.inicioDeLinea = new ArrayList<Integer>();
        setSize(1060, 640);
        setLocationRelativeTo(padre);
        setLayout(new BorderLayout(8, 8));

        lblResumen = new JLabel();
        lblResumen.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));
        lblResumen.setFont(lblResumen.getFont().deriveFont(Font.BOLD, 13f));
        add(lblResumen, BorderLayout.NORTH);

        areaHex = new JTextPane();
        areaHex.setEditable(false);
        areaHex.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        add(new JScrollPane(areaHex), BorderLayout.CENTER);

        JPanel derecha = new JPanel(new BorderLayout(6, 6));
        derecha.setPreferredSize(new Dimension(330, 400));
        derecha.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));
        panelLeyenda = new JPanel(new GridLayout(0, 1, 4, 4));
        JPanel envoltura = new JPanel(new BorderLayout());
        envoltura.add(panelLeyenda, BorderLayout.NORTH);
        JScrollPane scrollLeyenda = new JScrollPane(envoltura);
        scrollLeyenda.setBorder(BorderFactory.createTitledBorder("Secciones (clic para ir)"));
        derecha.add(scrollLeyenda, BorderLayout.CENTER);
        areaProblemas = new JTextArea(6, 20);
        areaProblemas.setEditable(false);
        areaProblemas.setLineWrap(true);
        areaProblemas.setWrapStyleWord(true);
        JScrollPane scrollProblemas = new JScrollPane(areaProblemas);
        scrollProblemas.setBorder(BorderFactory.createTitledBorder("Validación"));
        derecha.add(scrollProblemas, BorderLayout.SOUTH);
        add(derecha, BorderLayout.EAST);

        JPanel abajo = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btnCopiar = new JButton("Copiar tabla de offsets");
        btnAbrir = new JButton("Abrir otro archivo...");
        btnCopiar.addActionListener(this);
        btnAbrir.addActionListener(this);
        abajo.add(btnCopiar);
        abajo.add(btnAbrir);
        add(abajo, BorderLayout.SOUTH);

        cargar(archivo);
    }

    public void cargar(File nuevo) {
        archivo = nuevo;
        byte[] datos = null;
        try (FileInputStream entrada = new FileInputStream(nuevo)) {
            if (nuevo.length() > ConstantesEdt.MAX_ARCHIVO) {
                throw new IOException("El archivo es demasiado grande para mostrarlo.");
            }
            datos = entrada.readAllBytes();
        } catch (IOException e) {
            mapa = null;
            lblResumen.setText("No se pudo leer " + nuevo.getName());
            areaHex.setText("");
            panelLeyenda.removeAll();
            botonesRegion.clear();
            areaProblemas.setText(e.getMessage());
            revalidate();
            repaint();
            return;
        }
        mapa = new MapaBytes(datos);
        mostrarResumen();
        mostrarLeyenda();
        mostrarHex();
        mostrarProblemas();
        setTitle("Estructura de " + nuevo.getName());
    }

    private void mostrarResumen() {
        String crc = "CRC no verificable";
        if (mapa.tieneCrc()) {
            if (mapa.isCrcCorrecto()) {
                crc = "CRC32 correcto";
            } else {
                crc = "CRC32 NO coincide";
            }
        }
        String compresion = "sin comprimir";
        if (mapa.isComprimido()) {
            compresion = "comprimido";
        }
        lblResumen.setText(archivo.getName() + "   ·   " + mapa.getDatos().length + " bytes   ·   "
                + mapa.getNumSecciones() + " secciones   ·   " + compresion + "   ·   " + crc);
    }

    private void mostrarLeyenda() {
        panelLeyenda.removeAll();
        botonesRegion.clear();
        List<MapaBytes.Region> regiones = mapa.getRegiones();
        for (int i = 0; i < regiones.size(); i++) {
            MapaBytes.Region r = regiones.get(i);
            String texto = "<html><b>" + r.getNombre() + "</b><br>bytes " + r.getInicio() + " – "
                    + (r.getFin() - 1) + " (" + r.getTamano() + " B)";
            if (r.getTipo() > 0 && r.getOriginal() != r.getTamano()) {
                texto = texto + ", original " + r.getOriginal() + " B";
            }
            texto = texto + "</html>";
            JButton boton = new JButton(texto);
            boton.setHorizontalAlignment(JButton.LEFT);
            boton.setBackground(colorDe(r.getTipo()));
            boton.setOpaque(true);
            boton.setBorderPainted(false);
            boton.addActionListener(this);
            botonesRegion.add(boton);
            panelLeyenda.add(boton);
        }
        panelLeyenda.revalidate();
        panelLeyenda.repaint();
    }

    private void mostrarHex() {
        byte[] datos = mapa.getDatos();
        int total = Math.min(datos.length, MAXIMO_MOSTRADO);
        StyledDocument doc = areaHex.getStyledDocument();
        inicioDeLinea.clear();
        areaHex.setText("");
        SimpleAttributeSet normal = new SimpleAttributeSet();
        SimpleAttributeSet gris = new SimpleAttributeSet();
        StyleConstants.setForeground(gris, Color.GRAY);
        try {
            for (int linea = 0; linea < total; linea = linea + BYTES_POR_LINEA) {
                inicioDeLinea.add(doc.getLength());
                doc.insertString(doc.getLength(), String.format("%08X  ", linea), gris);
                int fin = Math.min(linea + BYTES_POR_LINEA, total);
                StringBuilder tramo = new StringBuilder();
                Color colorTramo = null;
                for (int i = linea; i < fin; i++) {
                    Color color = colorDe(tipoEn(i));
                    if (colorTramo != null && !color.equals(colorTramo)) {
                        insertarConFondo(doc, tramo.toString(), colorTramo);
                        tramo.setLength(0);
                    }
                    colorTramo = color;
                    tramo.append(String.format("%02X ", datos[i] & 0xFF));
                }
                insertarConFondo(doc, tramo.toString(), colorTramo);
                StringBuilder relleno = new StringBuilder();
                for (int i = fin; i < linea + BYTES_POR_LINEA; i++) {
                    relleno.append("   ");
                }
                StringBuilder ascii = new StringBuilder(" |");
                for (int i = linea; i < fin; i++) {
                    int b = datos[i] & 0xFF;
                    if (b >= 32 && b < 127) {
                        ascii.append((char) b);
                    } else {
                        ascii.append('.');
                    }
                }
                ascii.append("|\n");
                doc.insertString(doc.getLength(), relleno.toString() + ascii.toString(), normal);
            }
            if (datos.length > total) {
                doc.insertString(doc.getLength(), "\n... se muestran los primeros " + total + " de "
                        + datos.length + " bytes.\n", gris);
            }
        } catch (BadLocationException e) {
            areaHex.setText("No se pudo mostrar el contenido.");
        }
        areaHex.setCaretPosition(0);
    }

    private void insertarConFondo(StyledDocument doc, String texto, Color fondo) throws BadLocationException {
        SimpleAttributeSet atributos = new SimpleAttributeSet();
        StyleConstants.setBackground(atributos, fondo);
        doc.insertString(doc.getLength(), texto, atributos);
    }

    private void mostrarProblemas() {
        List<String> problemas = mapa.getProblemas();
        if (problemas.isEmpty()) {
            areaProblemas.setText("Estructura correcta: cabecera, índice, secciones y CRC32 en orden.");
            areaProblemas.setForeground(new Color(0, 110, 0));
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < problemas.size(); i++) {
                sb.append("• ").append(problemas.get(i)).append("\n");
            }
            areaProblemas.setText(sb.toString());
            areaProblemas.setForeground(new Color(170, 0, 0));
        }
        areaProblemas.setCaretPosition(0);
    }

    private int tipoEn(int posicion) {
        MapaBytes.Region r = mapa.regionDe(posicion);
        if (r == null) {
            return 0;
        }
        return r.getTipo();
    }

    public static Color colorDe(int tipo) {
        Color color = Color.WHITE;
        if (tipo == MapaBytes.CABECERA) {
            color = new Color(207, 216, 220);
        } else if (tipo == MapaBytes.INDICE) {
            color = new Color(255, 236, 153);
        } else if (tipo == MapaBytes.CRC) {
            color = new Color(255, 171, 171);
        } else if (tipo == ConstantesEdt.SEC_META) {
            color = new Color(197, 225, 165);
        } else if (tipo == ConstantesEdt.SEC_TEXTO) {
            color = new Color(179, 229, 252);
        } else if (tipo == ConstantesEdt.SEC_ESTILOS) {
            color = new Color(225, 190, 231);
        } else if (tipo == ConstantesEdt.SEC_PARRAFOS) {
            color = new Color(255, 204, 128);
        } else if (tipo == ConstantesEdt.SEC_TABLAS) {
            color = new Color(178, 223, 219);
        } else if (tipo == ConstantesEdt.SEC_IMAGENES) {
            color = new Color(248, 187, 208);
        }
        return color;
    }

    private void irA(int posicion) {
        int linea = posicion / BYTES_POR_LINEA;
        if (linea < inicioDeLinea.size()) {
            int caret = inicioDeLinea.get(linea);
            areaHex.setCaretPosition(caret);
            try {
                Rectangle2D lugar = areaHex.modelToView2D(caret);
                if (lugar != null) {
                    areaHex.scrollRectToVisible(lugar.getBounds());
                }
            } catch (BadLocationException e) {
                areaHex.setCaretPosition(caret);
            }
            areaHex.requestFocusInWindow();
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (e.getSource() == btnAbrir) {
            JFileChooser selector = new JFileChooser();
            if (archivo != null) {
                selector.setCurrentDirectory(archivo.getParentFile());
            }
            if (selector.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                cargar(selector.getSelectedFile());
            }
            return;
        }
        if (e.getSource() == btnCopiar) {
            if (mapa == null) {
                return;
            }
            StringSelection texto = new StringSelection(mapa.tablaDeOffsets());
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(texto, null);
            JOptionPane.showMessageDialog(this, "Tabla de offsets copiada (formato Markdown).",
                    "Copiado", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        for (int i = 0; i < botonesRegion.size(); i++) {
            if (e.getSource() == botonesRegion.get(i)) {
                irA(mapa.getRegiones().get(i).getInicio());
            }
        }
    }
}
