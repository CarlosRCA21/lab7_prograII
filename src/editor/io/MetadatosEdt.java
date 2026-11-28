/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package editor.io;

public final class MetadatosEdt {

    private final int version;
    private final boolean comprimido;
    private final long fechaCreacion, fechaModificacion;
    private final String autor, titulo;

    public MetadatosEdt(int version, boolean comprimido, long fechaCreacion, long fechaModificacion,
            String autor, String titulo) {
        this.version = version;
        this.comprimido = comprimido;
        this.fechaCreacion = fechaCreacion;
        this.fechaModificacion = fechaModificacion;
        this.autor = autor;
        this.titulo = titulo;
    }

    public int getVersion() {
        return version;
    }

    public boolean isComprimido() {
        return comprimido;
    }

    public long getFechaCreacion() {
        return fechaCreacion;
    }

    public long getFechaModificacion() {
        return fechaModificacion;
    }

    public String getAutor() {
        return autor;
    }

    public String getTitulo() {
        return titulo;
    }

    @Override
    public String toString() {
        return "Metadatos[v" + version + (comprimido ? " comprimido" : "") + " autor=" + autor + " titulo=" + titulo + "]";
    }
}
