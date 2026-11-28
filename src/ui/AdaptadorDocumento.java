
package ui;

import model.DocumentoEdt;
import model.Parrafo;
import model.Run;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.Style;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyleContext;
import javax.swing.text.StyledDocument;

public class AdaptadorDocumento{
    public static final String FUENTE_BASE = "SansSerif";
    public static final int TAMANO_BASE = 14;

    public static StyledDocument nuevoDocumento(){
        DefaultStyledDocument doc = new DefaultStyledDocument();
        Style base = doc.getStyle(StyleContext.DEFAULT_STYLE);
        StyleConstants.setFontFamily(base, FUENTE_BASE);
        StyleConstants.setFontSize(base, TAMANO_BASE);
        return doc;
    }

    public static DocumentoEdt aModelo(StyledDocument doc, String autor, String titulo){
        DocumentoEdt modelo = new DocumentoEdt();
        modelo.setAutor(autor);
        modelo.setTitulo(titulo);

        int largo = doc.getLength();
        try {
            modelo.setTexto(doc.getText(0, largo));
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }

        List<Run> runs = new ArrayList<>();
        int pos = 0;
        while (pos < largo) {
            Element elemento = doc.getCharacterElement(pos);
            int inicio = elemento.getStartOffset();
            int fin = Math.min(elemento.getEndOffset(), largo);
            Run nuevo = crearRun(elemento.getAttributes(), inicio, fin - inicio);

            Run ultimo = null;
            if (!runs.isEmpty()) {
                ultimo = runs.get(runs.size() - 1);
            }

            if (ultimo != null && ultimo.mismoFormato(nuevo)) {
                ultimo.setLongitud(ultimo.getLongitud() + nuevo.getLongitud());
            } else {
                runs.add(nuevo);
            }
            pos = elemento.getEndOffset();
        }
        modelo.setRuns(runs);

        List<Parrafo> parrafos = new ArrayList<>();
        pos = 0;
        while (pos <= largo) {
            Element p = doc.getParagraphElement(pos);
            AttributeSet attrs = p.getAttributes();
            parrafos.add(new Parrafo(
                    p.getStartOffset(),
                    StyleConstants.getAlignment(attrs),
                    StyleConstants.getLineSpacing(attrs),
                    Parrafo.SIN_LISTA));
            pos = p.getEndOffset();
        }
        modelo.setParrafos(parrafos);

        return modelo;
    }

    private static Run crearRun(AttributeSet attrs, int inicio, int longitud){
        int banderas = 0;
        if(StyleConstants.isBold(attrs)){
            banderas = banderas | Run.NEGRITA;
        }
        if(StyleConstants.isItalic(attrs)){
            banderas = banderas | Run.CURSIVA;
        }
        if(StyleConstants.isUnderline(attrs)){
            banderas = banderas | Run.SUBRAYADO;
        }
        if(StyleConstants.isStrikeThrough(attrs)){
            banderas = banderas | Run.TACHADO;
        }
        Color color = StyleConstants.getForeground(attrs);
        return new Run(inicio, longitud,
                StyleConstants.getFontFamily(attrs),
                StyleConstants.getFontSize(attrs),
                banderas,
                color.getRed(), color.getGreen(), color.getBlue());
    }

    public static StyledDocument aDocumento(DocumentoEdt modelo){
        StyledDocument doc = nuevoDocumento();
        try{
            doc.insertString(0, modelo.getTexto(), null);
        }catch(BadLocationException e){
            throw new IllegalStateException(e);
        }

        for(Run r : modelo.getRuns()){
            SimpleAttributeSet attrs = new SimpleAttributeSet();
            StyleConstants.setFontFamily(attrs, r.getFuente());
            StyleConstants.setFontSize(attrs, r.getTamano());
            StyleConstants.setBold(attrs, r.esNegrita());
            StyleConstants.setItalic(attrs, r.esCursiva());
            StyleConstants.setUnderline(attrs, r.esSubrayado());
            StyleConstants.setStrikeThrough(attrs, r.esTachado());
            StyleConstants.setForeground(attrs, new Color(r.getRojo(), r.getVerde(), r.getAzul()));
            doc.setCharacterAttributes(r.getInicio(), r.getLongitud(), attrs, false);
        }

        for(Parrafo p : modelo.getParrafos()){
            SimpleAttributeSet attrs = new SimpleAttributeSet();
            StyleConstants.setAlignment(attrs, p.getAlineacion());
            StyleConstants.setLineSpacing(attrs, p.getInterlineado());
            doc.setParagraphAttributes(p.getInicio(), 1, attrs, false);
        }

        return doc;
    }
}
