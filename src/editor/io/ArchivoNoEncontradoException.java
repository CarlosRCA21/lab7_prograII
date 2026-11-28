/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package editor.io;

public class ArchivoNoEncontradoException extends EdtException {

    private static final long serialVersionUID = 1L;

    public ArchivoNoEncontradoException(String mensaje) {
        super(mensaje);
    }

    public ArchivoNoEncontradoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
