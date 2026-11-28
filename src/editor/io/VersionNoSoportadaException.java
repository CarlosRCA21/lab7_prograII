/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package editor.io;

public class VersionNoSoportadaException extends EdtException {

    private static final long serialVersionUID = 1L;
    private final int version;

    public VersionNoSoportadaException(int version) {
        super("Versión no soportada: " + version + " (esta aplicación soporta la " + ConstantesEdt.VERSION + ").");
        this.version = version;
    }

    public int getVersion() {
        return version;
    }
}
