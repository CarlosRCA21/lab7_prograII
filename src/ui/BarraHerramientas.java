
package ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JSpinner;
import javax.swing.JTextPane;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.SpinnerNumberModel;
import javax.swing.text.AttributeSet;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

public class BarraHerramientas extends JToolBar{
    private JTextPane panel;
    private JComboBox<String> comboFuente;
    private JSpinner spinnerTamano;
    private JButton botonColor;
    private JToggleButton botonNegrita;
    private JToggleButton botonCursiva;
    private JToggleButton botonSubrayado;
    private JToggleButton botonTachado;
    private JToggleButton[] botonesAlineacion;
    private Color colorActual = Color.BLACK;
    private boolean actualizando = false;
    
    public BarraHerramientas(JTextPane panel){
        this.panel = panel;
        setFloatable(false);

        String[] fuentes = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        comboFuente = new JComboBox<>(fuentes);
        comboFuente.setMaximumSize(comboFuente.getPreferredSize());
        comboFuente.addActionListener(e ->{
            if(actualizando){
                return;
            }
            SimpleAttributeSet attrs = new SimpleAttributeSet();
            StyleConstants.setFontFamily(attrs, (String) comboFuente.getSelectedItem());
            aplicarFormato(attrs);
        });
        add(comboFuente);

        spinnerTamano = new JSpinner(new SpinnerNumberModel(AdaptadorDocumento.TAMANO_BASE, 8, 72, 1));
        spinnerTamano.setMaximumSize(spinnerTamano.getPreferredSize());
        spinnerTamano.addChangeListener(e ->{
            if(actualizando){
                return;
            }
            SimpleAttributeSet attrs = new SimpleAttributeSet();
            StyleConstants.setFontSize(attrs, (Integer) spinnerTamano.getValue());
            aplicarFormato(attrs);
        });
        add(spinnerTamano);
        addSeparator();

        botonColor = new JButton("A");
        botonColor.setToolTipText("Color de fuente");
        botonColor.addActionListener(e -> {
            Color elegido = JColorChooser.showDialog(this, "Color de fuente", colorActual);
            if(elegido != null){
                colorActual = elegido;
                botonColor.setForeground(elegido);
                SimpleAttributeSet attrs = new SimpleAttributeSet();
                StyleConstants.setForeground(attrs, elegido);
                aplicarFormato(attrs);
            }
        });
        add(botonColor);
        addSeparator();

        botonNegrita = new JToggleButton("N");
        botonNegrita.setFont(botonNegrita.getFont().deriveFont(Font.BOLD));
        botonNegrita.addActionListener(e -> {
            SimpleAttributeSet attrs = new SimpleAttributeSet();
            StyleConstants.setBold(attrs, botonNegrita.isSelected());
            aplicarFormato(attrs);
        });
        add(botonNegrita);

        botonCursiva = new JToggleButton("K");
        botonCursiva.setFont(botonCursiva.getFont().deriveFont(Font.ITALIC));
        botonCursiva.addActionListener(e -> {
            SimpleAttributeSet attrs = new SimpleAttributeSet();
            StyleConstants.setItalic(attrs, botonCursiva.isSelected());
            aplicarFormato(attrs);
        });
        add(botonCursiva);

        botonSubrayado = new JToggleButton("S");
        botonSubrayado.addActionListener(e -> {
            SimpleAttributeSet attrs = new SimpleAttributeSet();
            StyleConstants.setUnderline(attrs, botonSubrayado.isSelected());
            aplicarFormato(attrs);
        });
        add(botonSubrayado);

        botonTachado = new JToggleButton("T");
        botonTachado.addActionListener(e -> {
            SimpleAttributeSet attrs = new SimpleAttributeSet();
            StyleConstants.setStrikeThrough(attrs, botonTachado.isSelected());
            aplicarFormato(attrs);
        });
        add(botonTachado);
        addSeparator();

        String[] nombres = {"Izq", "Cen", "Der", "Just"};
        botonesAlineacion = new JToggleButton[4];
        ButtonGroup grupo = new ButtonGroup();
        for(int i = 0; i < 4; i++){
            final int alineacion = i;
            botonesAlineacion[i] = new JToggleButton(nombres[i]);
            grupo.add(botonesAlineacion[i]);
            botonesAlineacion[i].addActionListener(e -> {
                SimpleAttributeSet attrs = new SimpleAttributeSet();
                StyleConstants.setAlignment(attrs, alineacion);
                int inicio = panel.getSelectionStart();
                int fin = panel.getSelectionEnd();
                panel.getStyledDocument().setParagraphAttributes(inicio, fin - inicio, attrs, false);
                panel.requestFocusInWindow();
            });
            add(botonesAlineacion[i]);
        }
    }

    private void aplicarFormato(SimpleAttributeSet attrs){
        int inicio = panel.getSelectionStart();
        int fin = panel.getSelectionEnd();
        if(inicio != fin){
            panel.getStyledDocument().setCharacterAttributes(inicio, fin - inicio, attrs, false);
        }else{
            panel.getInputAttributes().addAttributes(attrs);
        }
        panel.requestFocusInWindow();
    }

    public void actualizarDesdeCursor(){
        actualizando = true;

        StyledDocument doc = panel.getStyledDocument();
        int inicio = panel.getSelectionStart();
        int fin = panel.getSelectionEnd();

        AttributeSet attrs;
        if(inicio == fin){
            attrs = panel.getInputAttributes();
        }else{
            attrs = doc.getCharacterElement(inicio).getAttributes();
        }

        comboFuente.setSelectedItem(StyleConstants.getFontFamily(attrs));
        spinnerTamano.setValue(StyleConstants.getFontSize(attrs));
        botonNegrita.setSelected(StyleConstants.isBold(attrs));
        botonCursiva.setSelected(StyleConstants.isItalic(attrs));
        botonSubrayado.setSelected(StyleConstants.isUnderline(attrs));
        botonTachado.setSelected(StyleConstants.isStrikeThrough(attrs));

        colorActual = StyleConstants.getForeground(attrs);
        botonColor.setForeground(colorActual);

        AttributeSet attrsParrafo = doc.getParagraphElement(inicio).getAttributes();
        int alineacion = StyleConstants.getAlignment(attrsParrafo);
        if(alineacion >= 0 && alineacion < 4){
            botonesAlineacion[alineacion].setSelected(true);
        }

        actualizando = false;
    }
}
