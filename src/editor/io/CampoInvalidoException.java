/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package editor.io;


public class CampoInvalidoException extends EdtException {

    private static final long serialVersionUID = 1L;

    public CampoInvalidoException(String mensaje) {
        super(mensaje);
    }

    public CampoInvalidoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
