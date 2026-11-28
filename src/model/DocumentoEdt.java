
package model;

import java.util.ArrayList;
import java.util.List;

public class DocumentoEdt {
    private String autor = "";
    private String titulo = "";
    private String texto = "";
    private long fechaCreacion;
    private long fechaModificacion;
    private List<Run> runs = new ArrayList<>();
    private List<Parrafo> parrafos = new ArrayList<>();

    public String getAutor(){
        return autor;
    }

    public void setAutor(String autor){
        this.autor = autor;
    }

    public String getTitulo(){
        return titulo;
    }

    public void setTitulo(String titulo){
        this.titulo = titulo;
    }

    public String getTexto(){
        return texto;
    }

    public void setTexto(String texto){
        this.texto = texto;
    }

    public long getFechaCreacion(){
        return fechaCreacion;
    }

    public void setFechaCreacion(long fechaCreacion){
        this.fechaCreacion = fechaCreacion;
    }

    public long getFechaModificacion(){
        return fechaModificacion;
    }

    public void setFechaModificacion(long fechaModificacion){
        this.fechaModificacion = fechaModificacion;
    }

    public List<Run> getRuns(){
        return runs;
    }

    public void setRuns(List<Run> runs){
        this.runs = runs;
    }

    public List<Parrafo> getParrafos(){
        return parrafos;
    }

    public void setParrafos(List<Parrafo> parrafos){
        this.parrafos = parrafos;
    }

    public boolean mismoContenido(DocumentoEdt otro){
        return autor.equals(otro.autor)
                && titulo.equals(otro.titulo)
                && texto.equals(otro.texto)
                && fechaCreacion == otro.fechaCreacion
                && runs.equals(otro.runs)
                && parrafos.equals(otro.parrafos);
    }
}
